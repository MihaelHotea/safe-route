package com.Mihael.saferoute;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Graph {

    private final Map<Long, Integer> idToIndex = new HashMap<>();
    private final List<double[]> coords = new ArrayList<>();
    private final List<List<Edge>> edges = new ArrayList<>();
    private int edgeCount = 0;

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
        double meters = distanceMeters(coords.get(a), coords.get(b));
        edges.get(a).add(new Edge(b, meters));
        edges.get(b).add(new Edge(a, meters));
        edgeCount += 2;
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
    public int nearestNode(double lat, double lon) {
        int best = -1;
        double bestMeters = Double.MAX_VALUE;
        double[] point = {lat, lon};
        for (int i = 0; i < coords.size(); i++) {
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