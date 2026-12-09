package com.Mihael.saferoute;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RoutePlannerTest {

    @Test
    void returnsCoordinatesInLonLatOrder() {
        Graph g = new Graph();
        int a = g.nodeIndex(1, 46.770, 23.590);
        int b = g.nodeIndex(2, 46.771, 23.591);
        g.addRoad(a, b);
        g.markLargestComponent();
        RoutePlanner planner = new RoutePlanner(g);

        RoutePlanner.Result result = planner.plan(46.770, 23.590, 46.771, 23.591, Profile.FASTEST);

        assertEquals(2, result.coordinates().size());
        assertEquals(23.590, result.coordinates().get(0)[0], 1e-9);
        assertEquals(46.770, result.coordinates().get(0)[1], 1e-9);
    }

    @Test
    void rejectsPointsFarFromRoads() {
        Graph g = new Graph();
        int a = g.nodeIndex(1, 46.770, 23.590);
        int b = g.nodeIndex(2, 46.771, 23.591);
        g.addRoad(a, b);
        g.markLargestComponent();
        RoutePlanner planner = new RoutePlanner(g);

        assertThrows(IllegalArgumentException.class,
                () -> planner.plan(10.0, 10.0, 46.771, 23.591, Profile.SAFEST));
    }
    @Test
    void safestRouteAvoidsReportedHazards() {
        Graph g = new Graph();
        int a = g.nodeIndex(1, 46.770, 23.590);
        int b = g.nodeIndex(2, 46.770, 23.591);
        int c = g.nodeIndex(3, 46.770, 23.592);
        int d = g.nodeIndex(4, 46.7708, 23.591);
        g.addRoad(a, b);
        g.addRoad(b, c);
        g.addRoad(a, d);
        g.addRoad(d, c);
        g.markLargestComponent();
        RoutePlanner planner = new RoutePlanner(g);
        planner.updateHazards(List.of(new RoutePlanner.HazardPoint(46.770, 23.591, "pothole")));

        RoutePlanner.Result fastest = planner.plan(46.770, 23.590, 46.770, 23.592, Profile.FASTEST);
        RoutePlanner.Result safest = planner.plan(46.770, 23.590, 46.770, 23.592, Profile.SAFEST);

        assertEquals(1, fastest.hazardsPassed());
        assertEquals(0, safest.hazardsPassed());
        assertTrue(safest.meters() > fastest.meters());
    }
}
