package com.Mihael.saferoute;

import com.Mihael.saferoute.Graph;
import com.Mihael.saferoute.Router;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

class RouterTest {

    @Test
    void picksTheShorterPath() {
        Graph g = new Graph();
        int a = g.nodeIndex(1, 0.00, 0.00);
        int b = g.nodeIndex(2, 0.00, 0.01);
        int c = g.nodeIndex(3, 0.00, 0.02);
        int d = g.nodeIndex(4, 0.05, 0.01);
        g.addRoad(a, b);
        g.addRoad(b, c);
        g.addRoad(a, d);
        g.addRoad(d, c);

        Router.Route route = Router.shortestPath(g, a, c);

        assertNotNull(route);
        assertEquals(List.of(a, b, c), route.nodes());
        assertEquals(2224, route.meters(), 5);
    }

    @Test
    void returnsNullWhenNotConnected() {
        Graph g = new Graph();
        int a = g.nodeIndex(1, 0.0, 0.0);
        int b = g.nodeIndex(2, 1.0, 1.0);

        assertNull(Router.shortestPath(g, a, b));
    }
    @Test
    void astarGivesSameResultAsDijkstra() {
        Graph g = new Graph();
        int a = g.nodeIndex(1, 0.00, 0.00);
        int b = g.nodeIndex(2, 0.00, 0.01);
        int c = g.nodeIndex(3, 0.00, 0.02);
        int d = g.nodeIndex(4, 0.05, 0.01);
        g.addRoad(a, b);
        g.addRoad(b, c);
        g.addRoad(a, d);
        g.addRoad(d, c);

        Router.Route dijkstra = Router.shortestPath(g, a, c);
        Router.Route astar = Router.astar(g, a, c);

        assertEquals(dijkstra.nodes(), astar.nodes());
        assertEquals(dijkstra.meters(), astar.meters(), 0.001);
    }

    @Test
    void respectsOneWayStreets() {
        Graph g = new Graph();
        int a = g.nodeIndex(1, 0.0, 0.00);
        int b = g.nodeIndex(2, 0.0, 0.01);
        int c = g.nodeIndex(3, 0.01, 0.005);
        g.addDirectedRoad(a, b, 1.0);
        g.addRoad(b, c);
        g.addRoad(c, a);

        assertEquals(List.of(a, b), Router.astar(g, a, b).nodes());
        assertEquals(List.of(b, c, a), Router.astar(g, b, a).nodes());
    }
    @Test
    void safestPrefersQuietRoadEvenIfLonger() {
        Graph g = new Graph();
        int a = g.nodeIndex(1, 0.0, 0.00);
        int b = g.nodeIndex(2, 0.01, 0.01);
        int c = g.nodeIndex(3, 0.0, 0.02);
        g.addRoad(a, c, 3.5);
        g.addRoad(a, b, 1.0);
        g.addRoad(b, c, 1.0);

        assertEquals(List.of(a, c), Router.astar(g, a, c, Profile.FASTEST).nodes());
        assertEquals(List.of(a, b, c), Router.astar(g, a, c, Profile.SAFEST).nodes());
    }
    @Test
    void hazardCostSteersTheSafestRouteAway() {
        Graph g = new Graph();
        int a = g.nodeIndex(1, 0.0, 0.00);
        int b = g.nodeIndex(2, 0.0, 0.01);
        int c = g.nodeIndex(3, 0.0, 0.02);
        int d = g.nodeIndex(4, 0.01, 0.01);
        g.addRoad(a, b);
        g.addRoad(b, c);
        g.addRoad(a, d);
        g.addRoad(d, c);
        double[] hazards = new double[g.nodeCount()];
        hazards[b] = 5000;

        assertEquals(List.of(a, b, c), Router.astar(g, a, c, Profile.SAFEST).nodes());
        assertEquals(List.of(a, d, c), Router.astar(g, a, c, Profile.SAFEST, hazards).nodes());
    }
}