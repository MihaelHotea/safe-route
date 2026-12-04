package com.Mihael.saferoute;

import java.util.ArrayList;
import java.util.List;

public class RoutePlanner {

    private static final double MAX_SNAP_METERS = 500;

    public record Result(String profile, double meters, double cost, int settled, List<double[]> coordinates) {
    }

    private final Graph graph;

    public RoutePlanner(Graph graph) {
        this.graph = graph;
    }

    public Result plan(double fromLat, double fromLon, double toLat, double toLon, Profile profile) {
        int start = graph.nearestNode(fromLat, fromLon);
        int end = graph.nearestNode(toLat, toLon);
        if (graph.distanceFrom(fromLat, fromLon, start) > MAX_SNAP_METERS) {
            throw new IllegalArgumentException("The start point is too far from any road");
        }
        if (graph.distanceFrom(toLat, toLon, end) > MAX_SNAP_METERS) {
            throw new IllegalArgumentException("The end point is too far from any road");
        }

        Router.Route route = Router.astar(graph, start, end, profile);
        if (route == null) {
            return null;
        }

        List<double[]> coordinates = new ArrayList<>();
        for (int node : route.nodes()) {
            coordinates.add(new double[]{graph.lon(node), graph.lat(node)});
        }
        return new Result(profile.name().toLowerCase(), route.meters(), route.cost(), route.settled(), coordinates);
    }
}