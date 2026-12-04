package com.Mihael.saferoute;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OsmLoaderTest {

    @Test
    void skipsParkingAislesAndDriveways() {
        assertFalse(OsmLoader.isRideable(Map.of("highway", "service", "service", "parking_aisle")));
        assertFalse(OsmLoader.isRideable(Map.of("highway", "service", "service", "driveway")));
        assertTrue(OsmLoader.isRideable(Map.of("highway", "service")));
    }

    @Test
    void skipsPrivateRoadsUnlessBikesAreAllowed() {
        assertFalse(OsmLoader.isRideable(Map.of("highway", "residential", "access", "private")));
        assertTrue(OsmLoader.isRideable(
                Map.of("highway", "residential", "access", "private", "bicycle", "yes")));
    }
}
