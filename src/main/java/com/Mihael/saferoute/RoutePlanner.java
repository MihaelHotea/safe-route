package com.Mihael.saferoute;

import java.util.ArrayList;
import java.util.List;

public class RoutePlanner {

    private static final double MAX_SNAP_METERS = 500;
    private static final double MAX_HAZARD_SNAP_METERS = 40;
    private static final double MAX_NODE_COST = 1500;

    public record HazardPoint(double lat, double lon, String type) {
    }

    /** climbMeters is the total uphill along the route, or null when there is no elevation data. */
    public record Result(String profile, double meters, double cost, int settled, int hazardsPassed,
                         List<double[]> coordinates, Double climbMeters) {
    }

    private final Graph graph;
    private volatile double[] hazardCost;

    public RoutePlanner(Graph graph) {
        this.graph = graph;
    }

    public void updateHazards(List<HazardPoint> hazards) {
        double[] costs = new double[graph.nodeCount()];
        for (HazardPoint hazard : hazards) {
            int node = graph.nearestNode(hazard.lat(), hazard.lon());
            if (node < 0 || graph.distanceFrom(hazard.lat(), hazard.lon(), node) > MAX_HAZARD_SNAP_METERS) {
                continue;
            }
            costs[node] = Math.min(MAX_NODE_COST, costs[node] + hazardPenalty(hazard.type()));
        }
        hazardCost = costs;
    }

    static double hazardPenalty(String type) {
        return switch (type) {
            case "pothole" -> 150;
            case "blocked_lane" -> 400;
            case "construction" -> 800;
            case "dangerous_crossing" -> 300;
            case "broken_glass" -> 100;
            default -> 100;
        };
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

        double[] costs = hazardCost;
        double[] routingCosts = profile == Profile.SAFEST ? costs : null;
        Router.Route route = Router.astar(graph, start, end, profile, routingCosts);
        if (route == null) {
            return null;
        }

        List<double[]> coordinates = new ArrayList<>();
        int hazardsPassed = 0;
        double climb = 0;
        int previous = -1;
        for (int node : route.nodes()) {
            coordinates.add(new double[]{graph.lon(node), graph.lat(node)});
            if (costs != null && costs[node] > 0) {
                hazardsPassed++;
            }
            if (previous >= 0) {
                double rise = graph.elevation(node) - graph.elevation(previous);
                if (!Double.isNaN(rise) && rise > 0) {
                    climb += rise;
                }
            }
            previous = node;
        }
        Double climbMeters = Double.isNaN(graph.elevation(start)) ? null : climb;
        return new Result(profile.name().toLowerCase(), route.meters(), route.cost(), route.settled(),
                hazardsPassed, coordinates, climbMeters);
    }
}