package com.Mihael.saferoute;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Arrays;
public class Graph {

    private final Map<Long, Integer> idToIndex = new HashMap<>();
    private final List<double[]> coords = new ArrayList<>();
    private final List<List<Edge>> edges = new ArrayList<>();
    private int edgeCount = 0;
    private boolean[] inMain;
    private ComponentInfo components;
    private volatile SpatialGrid index;
    private double[] elevations;

    public record ComponentInfo(int count, int largest, int total) {
    }
    public int nodeIndex(long osmId, double lat, double lon) {
        Integer existing = idToIndex.get(osmId);
        if (existing != null) {
            return existing;
        }
        int index = coords.size();
        idToIndex.put(osmId, index);
        coords.add(new double[]{lat, lon});
        edges.add(new ArrayList<>());
        this.index = null;
        return index;
    }

    public void addRoad(int a, int b) {
        addRoad(a, b, 1.0);
    }

    public void addRoad(int a, int b, double penalty) {
        double meters = distanceMeters(coords.get(a), coords.get(b));
        double safeMeters = meters * penalty;
        edges.get(a).add(new Edge(b, meters, safeMeters));
        edges.get(b).add(new Edge(a, meters, safeMeters));
        edgeCount += 2;
    }

    public double averagePenalty(List<Integer> path) {
        double meters = 0;
        double safe = 0;
        for (int i = 0; i + 1 < path.size(); i++) {
            int from = path.get(i);
            int to = path.get(i + 1);
            Edge best = null;
            for (Edge edge : edges.get(from)) {
                if (edge.to() == to && (best == null || edge.safeMeters() < best.safeMeters())) {
                    best = edge;
                }
            }
            if (best != null) {
                meters += best.meters();
                safe += best.safeMeters();
            }
        }
        return meters == 0 ? 1.0 : safe / meters;
    }

    public void addDirectedRoad(int from, int to,double penalty)
    {
        double meters=distanceMeters(coords.get(from),coords.get(to));
        edges.get(from).add(new Edge(to,meters,meters*penalty));
    }
    public int nodeCount() {
        return coords.size();
    }

    public int edgeCount() {
        return edgeCount;
    }

    public List<Edge> edgesFrom(int node) {
        return edges.get(node);
    }

    public double lat(int node) {
        return coords.get(node)[0];
    }

    public double lon(int node) {
        return coords.get(node)[1];
    }

    public ComponentInfo markLargestComponent() {
        int n = coords.size();

        List<List<Integer>> reverse = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            reverse.add(new ArrayList<>());
        }
        for (int from = 0; from < n; from++) {
            for (Edge edge : edges.get(from)) {
                reverse.get(edge.to()).add(from);
            }
        }

        boolean[] visited = new boolean[n];
        int[] order = new int[n];
        int orderSize = 0;
        int[] stack = new int[n];
        int[] nextEdge = new int[n];

        for (int start = 0; start < n; start++) {
            if (visited[start]) {
                continue;
            }
            int top = 0;
            stack[top++] = start;
            visited[start] = true;
            while (top > 0) {
                int node = stack[top - 1];
                List<Edge> out = edges.get(node);
                if (nextEdge[node] < out.size()) {
                    int next = out.get(nextEdge[node]++).to();
                    if (!visited[next]) {
                        visited[next] = true;
                        stack[top++] = next;
                    }
                } else {
                    top--;
                    order[orderSize++] = node;
                }
            }
        }

        int[] component = new int[n];
        Arrays.fill(component, -1);
        int count = 0;
        int bestId = -1;
        int bestSize = 0;

        for (int i = n - 1; i >= 0; i--) {
            int start = order[i];
            if (component[start] != -1) {
                continue;
            }
            int size = 0;
            int top = 0;
            stack[top++] = start;
            component[start] = count;
            while (top > 0) {
                int node = stack[--top];
                size++;
                for (int previous : reverse.get(node)) {
                    if (component[previous] == -1) {
                        component[previous] = count;
                        stack[top++] = previous;
                    }
                }
            }
            if (size > bestSize) {
                bestSize = size;
                bestId = count;
            }
            count++;
        }

        inMain = new boolean[n];
        for (int i = 0; i < n; i++) {
            inMain[i] = component[i] == bestId;
        }
        components = new ComponentInfo(count, bestSize, n);
        this.index = null;
        return components;
    }
    public ComponentInfo components() {
        return components;
    }

    /**
     * Looks up the height of every node and makes climbing more expensive in the safest profile.
     * Call it once, after the roads are loaded. The plain distance (meters) is not changed.
     */
    public void applyElevation(ElevationModel model) {
        if (elevations != null) {
            throw new IllegalStateException("elevation was already applied");
        }
        int n = coords.size();
        double[] heights = new double[n];
        for (int i = 0; i < n; i++) {
            heights[i] = model.elevationAt(coords.get(i)[0], coords.get(i)[1]);
        }
        for (int from = 0; from < n; from++) {
            List<Edge> out = edges.get(from);
            for (int k = 0; k < out.size(); k++) {
                Edge edge = out.get(k);
                double rise = heights[edge.to()] - heights[from];
                if (Double.isNaN(rise)) {
                    continue;   // no elevation data here: leave the edge as it is
                }
                // very short edges would turn small height errors into huge slopes
                double grade = rise / Math.max(edge.meters(), 20.0);
                out.set(k, new Edge(edge.to(), edge.meters(), edge.safeMeters() * slopeFactor(grade)));
            }
        }
        this.elevations = heights;
    }

    /** Extra cost for a slope. Grade is rise divided by distance: 0.05 is a 5% climb. */
    static double slopeFactor(double grade) {
        if (grade > 0) {
            return Math.min(3.0, 1 + 10 * grade);          // 5% -> 1.5, 10% -> 2.0, 20% or more -> 3.0
        }
        double steepDownhill = -grade - 0.06;               // fast descents are risky beyond about 6%
        if (steepDownhill > 0) {
            return Math.min(1.5, 1 + 5 * steepDownhill);
        }
        return 1.0;
    }

    /** Height of a node in metres, or NaN when elevation was not applied or is unknown there. */
    public double elevation(int node) {
        return elevations == null ? Double.NaN : elevations[node];
    }

    /** Total metres climbed along a path (downhill parts are not subtracted). */
    public double climbMeters(List<Integer> path) {
        double climb = 0;
        for (int i = 0; i + 1 < path.size(); i++) {
            double rise = elevation(path.get(i + 1)) - elevation(path.get(i));
            if (!Double.isNaN(rise) && rise > 0) {
                climb += rise;
            }
        }
        return climb;
    }
    public int nearestNode(double lat, double lon) {
        SpatialGrid grid = index;
        if (grid == null) {
            grid = buildIndex();
        }
        return grid.nearest(lat, lon);
    }

    private synchronized SpatialGrid buildIndex() {
        SpatialGrid grid = index;
        if (grid == null) {
            grid = new SpatialGrid(coords, inMain);
            index = grid;
        }
        return grid;
    }

    /** Checks every node. Slow; kept so tests can compare it with the grid search. */
    int nearestNodeBruteForce(double lat, double lon) {
        int best = -1;
        double bestMeters = Double.MAX_VALUE;
        double[] point = {lat, lon};
        for (int i = 0; i < coords.size(); i++) {
            if (inMain != null && !inMain[i]) {
                continue;
            }
            double meters = distanceMeters(point, coords.get(i));
            if (meters < bestMeters) {
                bestMeters = meters;
                best = i;
            }
        }
        return best;
    }

    public double distanceFrom(double lat, double lon, int node) {
        return distanceMeters(new double[]{lat, lon}, coords.get(node));
    }

    public double straightLine(int a, int b) {
        return distanceMeters(coords.get(a), coords.get(b));
    }
    private static double distanceMeters(double[] p, double[] q) {
        double earthRadius = 6_371_000;
        double dLat = Math.toRadians(q[0] - p[0]);
        double dLon = Math.toRadians(q[1] - p[1]);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(p[0])) * Math.cos(Math.toRadians(q[0]))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return 2 * earthRadius * Math.asin(Math.sqrt(a));
    }

    /**
     * Grid of square cells (in degrees, with longitude scaled by cos(latitude)).
     * A search starts in the cell of the query point and widens ring by ring until
     * no unvisited cell can contain a closer node.
     */
    private static final class SpatialGrid {
        private static final double METERS_PER_DEGREE = 6_371_000 * Math.PI / 180;
        private static final double NODES_PER_CELL = 8;

        private final List<double[]> coords;
        private final double minX;
        private final double minY;
        private final double cellDeg;
        private final double lonScale;
        private final double cellMeters;
        private final int cols;
        private final int rows;
        private final int[] cellStart;
        private final int[] cellNodes;

        SpatialGrid(List<double[]> coords, boolean[] allowed) {
            this.coords = coords;

            double minLat = Double.MAX_VALUE;
            double maxLat = -Double.MAX_VALUE;
            double minLon = Double.MAX_VALUE;
            double maxLon = -Double.MAX_VALUE;
            int count = 0;
            for (int i = 0; i < coords.size(); i++) {
                if (allowed != null && !allowed[i]) {
                    continue;
                }
                double[] c = coords.get(i);
                minLat = Math.min(minLat, c[0]);
                maxLat = Math.max(maxLat, c[0]);
                minLon = Math.min(minLon, c[1]);
                maxLon = Math.max(maxLon, c[1]);
                count++;
            }

            if (count == 0) {
                minLat = maxLat = minLon = maxLon = 0;
            }
            double midLat = (minLat + maxLat) / 2;
            this.lonScale = Math.max(Math.cos(Math.toRadians(midLat)), 1e-6);
            this.minX = minLon * lonScale;
            this.minY = minLat;
            double width = Math.max((maxLon - minLon) * lonScale, 1e-6);
            double height = Math.max(maxLat - minLat, 1e-6);

            double cellsWanted = Math.max(1, count / NODES_PER_CELL);
            double cell = Math.sqrt(width * height / cellsWanted);
            cell = Math.max(cell, Math.max(width, height) / 2000);   // at most about 2000 cells per side
            this.cellDeg = cell;
            this.cols = (int) Math.floor(width / cell) + 1;
            this.rows = (int) Math.floor(height / cell) + 1;

            // metres per cell side, measured where it is smallest, with a little slack
            double maxAbsLat = Math.max(Math.abs(minLat), Math.abs(maxLat));
            double eastWest = Math.max(Math.cos(Math.toRadians(maxAbsLat)), 1e-6) / lonScale;
            this.cellMeters = cell * METERS_PER_DEGREE * Math.min(1.0, eastWest) * 0.98;

            this.cellStart = new int[cols * rows + 1];
            int[] cellOf = new int[coords.size()];
            for (int i = 0; i < coords.size(); i++) {
                if (allowed != null && !allowed[i]) {
                    cellOf[i] = -1;
                    continue;
                }
                double[] c = coords.get(i);
                int cell1 = cellIndex(column(c[1] * lonScale), row(c[0]));
                cellOf[i] = cell1;
                cellStart[cell1 + 1]++;
            }
            for (int i = 0; i < cols * rows; i++) {
                cellStart[i + 1] += cellStart[i];
            }
            this.cellNodes = new int[count];
            int[] fill = new int[cols * rows];
            for (int i = 0; i < coords.size(); i++) {
                if (cellOf[i] >= 0) {
                    cellNodes[cellStart[cellOf[i]] + fill[cellOf[i]]++] = i;
                }
            }
        }

        private int column(double x) {
            return Math.min(cols - 1, Math.max(0, (int) Math.floor((x - minX) / cellDeg)));
        }

        private int row(double y) {
            return Math.min(rows - 1, Math.max(0, (int) Math.floor((y - minY) / cellDeg)));
        }

        private int cellIndex(int col, int row) {
            return row * cols + col;
        }

        int nearest(double lat, double lon) {
            if (cellNodes.length == 0) {
                return -1;
            }
            double[] point = {lat, lon};
            int centerCol = column(lon * lonScale);
            int centerRow = row(lat);
            int best = -1;
            double bestMeters = Double.MAX_VALUE;
            int maxRing = Math.max(cols, rows);

            for (int ring = 0; ring <= maxRing; ring++) {
                int fromRow = centerRow - ring;
                int toRow = centerRow + ring;
                int fromCol = centerCol - ring;
                int toCol = centerCol + ring;
                for (int r = Math.max(0, fromRow); r <= Math.min(rows - 1, toRow); r++) {
                    boolean edgeRow = r == fromRow || r == toRow;
                    for (int c = Math.max(0, fromCol); c <= Math.min(cols - 1, toCol); c++) {
                        if (!edgeRow && c != fromCol && c != toCol) {
                            continue;   // inside the ring: already visited
                        }
                        int cell = cellIndex(c, r);
                        for (int k = cellStart[cell]; k < cellStart[cell + 1]; k++) {
                            int node = cellNodes[k];
                            double meters = distanceMeters(point, coords.get(node));
                            if (meters < bestMeters) {
                                bestMeters = meters;
                                best = node;
                            }
                        }
                    }
                }
                // every node in a farther ring is at least `ring` whole cells away
                if (best != -1 && bestMeters <= ring * cellMeters) {
                    break;
                }
            }
            return best;
        }
    }
}
