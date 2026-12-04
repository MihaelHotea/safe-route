package com.Mihael.saferoute;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GraphTest {

    @Test
    void deadEndOneWaySpurIsNotInTheMainPart() {
        Graph g = new Graph();
        int p = g.nodeIndex(1, 0.0, 0.00);
        int q = g.nodeIndex(2, 0.0, 0.01);
        int r = g.nodeIndex(3, 0.0, 0.02);
        g.addRoad(p, q);
        g.addDirectedRoad(q, r, 1.0);

        Graph.ComponentInfo info = g.markLargestComponent();

        assertEquals(2, info.largest());
        assertEquals(q, g.nearestNode(0.0, 0.02));
    }

    @Test
    void nearestNodeIgnoresIslands() {
        Graph g = new Graph();
        int a = g.nodeIndex(1, 0.0, 0.00);
        int b = g.nodeIndex(2, 0.0, 0.01);
        int c = g.nodeIndex(3, 0.0, 0.02);
        g.addRoad(a, b);
        g.addRoad(b, c);

        int x = g.nodeIndex(4, 0.5, 0.5);
        int y = g.nodeIndex(5, 0.5, 0.51);
        g.addRoad(x, y);

        Graph.ComponentInfo info = g.markLargestComponent();

        assertEquals(2, info.count());
        assertEquals(3, info.largest());
        assertEquals(c, g.nearestNode(0.5, 0.5));
    }
}
