package com.Mihael.saferoute;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class ElevationWiringTest {

    /** Fake terrain around 46N 23E that rises 5 m for every 0.001 degrees you go north. */
    private static Path tileFolder() throws IOException {
        Path dir = Files.createTempDirectory("hgt");
        int size = 121;
        try (DataOutputStream out = new DataOutputStream(Files.newOutputStream(dir.resolve("N46E023.hgt")))) {
            for (int row = 0; row < size; row++) {
                double lat = 47 - (double) row / (size - 1);
                for (int col = 0; col < size; col++) {
                    out.writeShort((int) Math.round(200 + 5000 * (lat - 46)));
                }
            }
        }
        return dir;
    }

    /** Four nodes on a line going north, each about 333 m from the next (about 1 km in total). */
    private static Graph roadGoingNorth() {
        Graph graph = new Graph();
        int[] nodes = new int[4];
        for (int i = 0; i < 4; i++) {
            nodes[i] = graph.nodeIndex(i + 1, 46.500 + i * 0.003, 23.5);
        }
        for (int i = 0; i + 1 < 4; i++) {
            graph.addRoad(nodes[i], nodes[i + 1]);
        }
        graph.markLargestComponent();
        return graph;
    }

    // ---- GraphConfig: the elevation folder is optional ----

    @Test
    void blankOrMissingFolderLeavesTheGraphFlatWithoutFailing() throws IOException {
        Graph graph = roadGoingNorth();
        assertFalse(GraphConfig.applyElevationIfAvailable(graph, ""));
        assertFalse(GraphConfig.applyElevationIfAvailable(graph, null));
        assertFalse(GraphConfig.applyElevationIfAvailable(graph, "/this/folder/does/not/exist"));
        assertTrue(Double.isNaN(graph.elevation(0)));
    }

    @Test
    void folderWithoutTilesIsIgnored() throws IOException {
        Graph graph = roadGoingNorth();
        Path empty = Files.createTempDirectory("empty");
        assertFalse(GraphConfig.applyElevationIfAvailable(graph, empty.toString()));
        assertTrue(Double.isNaN(graph.elevation(0)));
    }

    @Test
    void folderWithATileGivesTheGraphElevation() throws IOException {
        Graph graph = roadGoingNorth();
        assertTrue(GraphConfig.applyElevationIfAvailable(graph, tileFolder().toString()));
        assertEquals(200 + 5000 * 0.5, graph.elevation(0), 1.0);
    }

    // ---- RoutePlanner: climb in the result ----

    @Test
    void routeUpTheHillReportsItsClimb() throws IOException {
        Graph graph = roadGoingNorth();
        GraphConfig.applyElevationIfAvailable(graph, tileFolder().toString());
        RoutePlanner planner = new RoutePlanner(graph);

        for (Profile profile : Profile.values()) {
            RoutePlanner.Result result = planner.plan(46.500, 23.5, 46.509, 23.5, profile);
            assertNotNull(result.climbMeters());
            assertEquals(45.0, result.climbMeters(), 2.0, profile + " climb");
        }
    }

    @Test
    void routeDownTheHillHasNoClimb() throws IOException {
        Graph graph = roadGoingNorth();
        GraphConfig.applyElevationIfAvailable(graph, tileFolder().toString());
        RoutePlanner.Result result = new RoutePlanner(graph).plan(46.509, 23.5, 46.500, 23.5, Profile.SAFEST);
        assertNotNull(result.climbMeters());
        assertEquals(0.0, result.climbMeters(), 0.001);
    }

    @Test
    void climbIsNullWhenThereIsNoElevationData() {
        RoutePlanner.Result result = new RoutePlanner(roadGoingNorth()).plan(46.500, 23.5, 46.509, 23.5, Profile.SAFEST);
        assertNull(result.climbMeters());
    }

    @Test
    void safestRouteUphillCostsMoreThanItsDistanceButFastestDoesNot() throws IOException {
        Graph graph = roadGoingNorth();
        GraphConfig.applyElevationIfAvailable(graph, tileFolder().toString());
        RoutePlanner planner = new RoutePlanner(graph);
        RoutePlanner.Result fastest = planner.plan(46.500, 23.5, 46.509, 23.5, Profile.FASTEST);
        RoutePlanner.Result safest = planner.plan(46.500, 23.5, 46.509, 23.5, Profile.SAFEST);
        assertEquals(fastest.meters(), fastest.cost(), 0.001);
        assertTrue(safest.cost() > safest.meters() * 1.3, "uphill should add about 45%");
    }
}
