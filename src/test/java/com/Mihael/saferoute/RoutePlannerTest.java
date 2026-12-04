package com.Mihael.saferoute;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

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
}
