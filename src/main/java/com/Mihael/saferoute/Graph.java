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
        return components;
    }
    public ComponentInfo components() {
        return components;
    }
    public int nearestNode(double lat, double lon) {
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
}