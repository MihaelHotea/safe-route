package com.Mihael.saferoute;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.PriorityQueue;

public class Router {

    public record Route(List<Integer> nodes, double meters, double cost, int settled) {
    }

    private record Entry(int node, double dist, double priority) {
    }

    public static Route shortestPath(Graph graph, int source, int target) {
        return search(graph, source, target, Profile.FASTEST, false, null);
    }

    public static Route astar(Graph graph, int source, int target) {
        return search(graph, source, target, Profile.FASTEST, true, null);
    }

    public static Route astar(Graph graph, int source, int target, Profile profile) {
        return search(graph, source, target, profile, true, null);
    }

    public static Route astar(Graph graph, int source, int target, Profile profile, double[] nodeCost) {
        return search(graph, source, target, profile, true, nodeCost);
    }

    private static Route search(Graph graph, int source, int target, Profile profile, boolean useHeuristic,
                                double[] nodeCost) {
        int n = graph.nodeCount();
        double[] dist = new double[n];
        double[] length = new double[n];
        int[] previous = new int[n];
        Arrays.fill(dist, Double.POSITIVE_INFINITY);
        Arrays.fill(previous, -1);

        PriorityQueue<Entry> queue = new PriorityQueue<>((a, b) -> Double.compare(a.priority(), b.priority()));
        dist[source] = 0;
        queue.add(new Entry(source, 0, 0));
        int settled = 0;

        while (!queue.isEmpty()) {
            Entry current = queue.poll();
            if (current.dist() > dist[current.node()]) {
                continue;
            }
            settled++;
            if (current.node() == target) {
                break;
            }
            for (Edge edge : graph.edgesFrom(current.node())) {
                double weight = profile == Profile.SAFEST ? edge.safeMeters() : edge.meters();
                if (nodeCost != null) {
                    weight += nodeCost[edge.to()];
                }
                double candidate = current.dist() + weight;
                if (candidate < dist[edge.to()]) {
                    dist[edge.to()] = candidate;
                    length[edge.to()] = length[current.node()] + edge.meters();
                    previous[edge.to()] = current.node();
                    double priority = candidate;
                    if (useHeuristic) {
                        priority += graph.straightLine(edge.to(), target);
                    }
                    queue.add(new Entry(edge.to(), candidate, priority));
                }
            }
        }

        if (dist[target] == Double.POSITIVE_INFINITY) {
            return null;
        }
        List<Integer> path = new ArrayList<>();
        for (int at = target; at != -1; at = previous[at]) {
            path.add(at);
        }
        Collections.reverse(path);
        return new Route(path, length[target], dist[target], settled);
    }
}