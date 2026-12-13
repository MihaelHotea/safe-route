package com.Mihael.saferoute;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class ElevationTest {

    /** Height of the fake terrain: 5 m per 0.001 degrees north, 1 m per 0.001 degrees east. */
    private static double plane(double lat, double lon, int baseLat, int baseLon) {
        return 200 + 5000 * (lat - baseLat) + 1000 * (lon - baseLon);
    }

    /** Writes a tile the way SRTM stores it: big-endian 16-bit numbers, northern row first. */
    private static Path writeTile(String name, int baseLat, int baseLon, int size, Integer voidRow, Integer voidCol)
            throws IOException {
        Path dir = Files.createTempDirectory("hgt");
        try (DataOutputStream out = new DataOutputStream(Files.newOutputStream(dir.resolve(name)))) {
            for (int row = 0; row < size; row++) {
                for (int col = 0; col < size; col++) {
                    double lat = baseLat + 1 - (double) row / (size - 1);
                    double lon = baseLon + (double) col / (size - 1);
                    boolean missing = voidRow != null && voidCol != null && row == voidRow && col == voidCol;
                    out.writeShort(missing ? -32768 : (int) Math.round(plane(lat, lon, baseLat, baseLon)));
                }
            }
        }
        return dir;
    }

    private static ElevationModel cluj() throws IOException {
        return ElevationModel.load(writeTile("N46E023.hgt", 46, 23, 1201, null, null));
    }

    // ---- reading tiles ----

    @Test
    void elevationMatchesTheKnownTerrain() throws IOException {
        ElevationModel model = cluj();
        double[][] points = {{46.5, 23.5}, {46.1234, 23.8765}, {46.9, 23.1}, {46.77, 23.59}};
        for (double[] p : points) {
            assertEquals(plane(p[0], p[1], 46, 23), model.elevationAt(p[0], p[1]), 0.8, "at " + p[0] + "," + p[1]);
        }
    }

    @Test
    void northIsHigherThanSouth() throws IOException {
        ElevationModel model = cluj();
        assertTrue(model.elevationAt(46.9, 23.5) > model.elevationAt(46.1, 23.5) + 3000);
    }

    @Test
    void pointsOutsideEveryTileHaveNoElevation() throws IOException {
        ElevationModel model = cluj();
        assertTrue(Double.isNaN(model.elevationAt(45.5, 23.5)));
        assertTrue(Double.isNaN(model.elevationAt(50.0, 10.0)));
        assertTrue(Double.isNaN(ElevationModel.empty().elevationAt(46.77, 23.59)));
    }

    @Test
    void tileEdgesDoNotCrash() throws IOException {
        ElevationModel model = cluj();
        double[][] edges = {{46.0, 23.0}, {46.0, 23.999999}, {46.999999, 23.0}, {46.999999, 23.999999}};
        for (double[] p : edges) {
            assertTrue(!Double.isNaN(model.elevationAt(p[0], p[1])), "edge " + p[0] + "," + p[1]);
        }
    }

    @Test
    void southernAndWesternTilesAreNamedAndReadCorrectly() throws IOException {
        ElevationModel model = ElevationModel.load(writeTile("S34W071.hgt", -34, -71, 121, null, null));
        assertEquals(plane(-33.5, -70.5, -34, -71), model.elevationAt(-33.5, -70.5), 0.8);
    }

    @Test
    void aSampleWithNoDataIsSkippedNotTreatedAsZero() throws IOException {
        // sample at row 600, column 600 is the point 46.5 N, 23.5 E
        ElevationModel model = ElevationModel.load(writeTile("N46E023.hgt", 46, 23, 1201, 600, 600));
        double value = model.elevationAt(46.5, 23.5);
        assertTrue(!Double.isNaN(value));
        assertEquals(plane(46.5, 23.5, 46, 23), value, 10.0);
    }

    @Test
    void aTileWithOnlyMissingDataGivesNaN() throws IOException {
        Path dir = Files.createTempDirectory("hgt");
        try (DataOutputStream out = new DataOutputStream(Files.newOutputStream(dir.resolve("N46E023.hgt")))) {
            for (int i = 0; i < 121 * 121; i++) {
                out.writeShort(-32768);
            }
        }
        assertTrue(Double.isNaN(ElevationModel.load(dir).elevationAt(46.5, 23.5)));
    }

    @Test
    void aFileThatIsNotASquareGridIsRejected() throws IOException {
        Path dir = Files.createTempDirectory("hgt");
        Files.write(dir.resolve("N46E023.hgt"), new byte[1000]);
        assertThrows(IOException.class, () -> ElevationModel.load(dir));
    }

    @Test
    void otherFilesInTheFolderAreIgnored() throws IOException {
        Path dir = writeTile("N46E023.hgt", 46, 23, 121, null, null);
        Files.writeString(dir.resolve("notes.txt"), "not a tile");
        assertEquals(1, ElevationModel.load(dir).tileCount());
    }

    // ---- slopes in the graph ----

    @Test
    void slopeFactorGrowsWithClimbAndOnlyPunishesSteepDescents() {
        assertEquals(1.0, Graph.slopeFactor(0.0), 1e-9);
        assertEquals(1.5, Graph.slopeFactor(0.05), 1e-9);
        assertEquals(2.0, Graph.slopeFactor(0.10), 1e-9);
        assertEquals(3.0, Graph.slopeFactor(0.50), 1e-9);
        assertEquals(1.0, Graph.slopeFactor(-0.03), 1e-9);
        assertEquals(1.2, Graph.slopeFactor(-0.10), 1e-9);
        assertEquals(1.5, Graph.slopeFactor(-0.50), 1e-9);
    }

    @Test
    void uphillCostsMoreThanDownhillAndPlainDistanceIsUnchanged() throws IOException {
        Graph graph = new Graph();
        int low = graph.nodeIndex(1, 46.5000, 23.5);
        int high = graph.nodeIndex(2, 46.5045, 23.5);    // about 500 m north, 22.5 m higher
        graph.addRoad(low, high);
        double metersBefore = graph.edgesFrom(low).get(0).meters();

        graph.applyElevation(cluj());

        Edge up = graph.edgesFrom(low).get(0);
        Edge down = graph.edgesFrom(high).get(0);
        assertEquals(metersBefore, up.meters(), 1e-9);
        assertEquals(1.45, up.safeMeters() / up.meters(), 0.03);
        assertEquals(1.0, down.safeMeters() / down.meters(), 1e-9);
    }

    @Test
    void edgesWithoutElevationDataAreLeftAlone() throws IOException {
        Graph graph = new Graph();
        int a = graph.nodeIndex(1, 50.0, 10.0);          // no tile covers this
        int b = graph.nodeIndex(2, 50.0045, 10.0);
        graph.addRoad(a, b, 1.3);
        graph.applyElevation(cluj());
        Edge edge = graph.edgesFrom(a).get(0);
        assertEquals(1.3, edge.safeMeters() / edge.meters(), 1e-9);
        assertTrue(Double.isNaN(graph.elevation(a)));
    }

    @Test
    void elevationCanOnlyBeAppliedOnce() throws IOException {
        Graph graph = new Graph();
        graph.nodeIndex(1, 46.5, 23.5);
        graph.applyElevation(cluj());
        assertThrows(IllegalStateException.class, () -> graph.applyElevation(cluj()));
    }

    @Test
    void climbCountsOnlyTheUphillParts() throws IOException {
        Graph graph = new Graph();
        int a = graph.nodeIndex(1, 46.5000, 23.5);
        int b = graph.nodeIndex(2, 46.5045, 23.5);       // 22.5 m above a
        int c = graph.nodeIndex(3, 46.5010, 23.5);       // 5 m above a
        graph.applyElevation(cluj());
        assertEquals(5.0, graph.climbMeters(List.of(b, a, c)), 1.0);   // down 22.5 m, then up 5 m
        assertEquals(22.5, graph.climbMeters(List.of(a, b)), 1.0);
    }
}
