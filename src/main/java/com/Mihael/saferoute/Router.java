package com.Mihael.saferoute;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.PriorityQueue;

public class Router {

    public record Route(List<Integer> nodes, double meters, int settled) {
    }

    private record Entry(int node, double dist, double priority) {
    }

    public static Route shortestPath(Graph graph, int source, int target) {
        return search(graph, source, target, false);
    }

    public static Route astar(Graph graph, int source, int target) {
        return search(graph, source, target, true);
    }

    private static Route search(Graph graph, int source, int target, boolean useHeuristic) {
        int n = graph.nodeCount();
        double[] dist = new double[n];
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
                double candidate = current.dist() + edge.meters();
                if (candidate < dist[edge.to()]) {
                    dist[edge.to()] = candidate;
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
        return new Route(path, dist[target], settled);
    }
}