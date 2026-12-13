
package com.Mihael.saferoute;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Random;
import org.junit.jupiter.api.Test;

class GraphNearestNodeTest {

    private static final double MIN_LAT = 46.74;
    private static final double MAX_LAT = 46.80;
    private static final double MIN_LON = 23.54;
    private static final double MAX_LON = 23.66;

    /** One long connected chain plus a few small separate pieces that must be ignored. */
    private static Graph randomGraph(Random random, int nodes, int separatePieces) {
        Graph graph = new Graph();
        int[] ids = new int[nodes];
        for (int i = 0; i < nodes; i++) {
            double lat = MIN_LAT + random.nextDouble() * (MAX_LAT - MIN_LAT);
            double lon = MIN_LON + random.nextDouble() * (MAX_LON - MIN_LON);
            ids[i] = graph.nodeIndex(i + 1, lat, lon);
        }
        int mainEnd = nodes - separatePieces * 20;
        for (int i = 0; i + 1 < mainEnd; i++) {
            graph.addRoad(ids[i], ids[i + 1]);
        }
        for (int piece = 0; piece < separatePieces; piece++) {
            int start = mainEnd + piece * 20;
            for (int i = start; i + 1 < start + 20; i++) {
                graph.addRoad(ids[i], ids[i + 1]);
            }
        }
        graph.markLargestComponent();
        return graph;
    }

    private static void assertSameAsBruteForce(Graph graph, double lat, double lon) {
        int fast = graph.nearestNode(lat, lon);
        int slow = graph.nearestNodeBruteForce(lat, lon);
        assertEquals(graph.distanceFrom(lat, lon, slow), graph.distanceFrom(lat, lon, fast), 1e-6,
                "wrong nearest node for " + lat + "," + lon);
    }

    @Test
    void gridSearchFindsTheSameDistanceAsBruteForce() {
        Random random = new Random(42);
        Graph graph = randomGraph(random, 5_000, 10);
        for (int i = 0; i < 3_000; i++) {
            assertSameAsBruteForce(graph,
                    MIN_LAT + random.nextDouble() * (MAX_LAT - MIN_LAT),
                    MIN_LON + random.nextDouble() * (MAX_LON - MIN_LON));
        }
    }

    @Test
    void pointsFarOutsideTheMapStillFindTheNearestNode() {
        Random random = new Random(7);
        Graph graph = randomGraph(random, 5_000, 10);
        for (int i = 0; i < 500; i++) {
            assertSameAsBruteForce(graph,
                    46.77 + (random.nextDouble() - 0.5) * 6,
                    23.6 + (random.nextDouble() - 0.5) * 8);
        }
    }

    @Test
    void emptyGraphReturnsMinusOne() {
        assertEquals(-1, new Graph().nearestNode(46.77, 23.59));
    }

    @Test
    void nodeAddedAfterAQueryIsFound() {
        Graph graph = new Graph();
        graph.nodeIndex(1, 46.70, 23.50);
        graph.nearestNode(46.77, 23.59);
        int added = graph.nodeIndex(2, 46.7701, 23.5901);
        assertEquals(added, graph.nearestNode(46.77, 23.59));
    }
}