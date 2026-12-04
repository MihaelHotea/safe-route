package com.Mihael.saferoute;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class OneWayTest {

    @Test
    void followsTheOnewayTag() {
        assertEquals(OneWay.Direction.FORWARD,
                OneWay.direction(Map.of("highway", "residential", "oneway", "yes")));
        assertEquals(OneWay.Direction.BACKWARD,
                OneWay.direction(Map.of("highway", "residential", "oneway", "-1")));
        assertEquals(OneWay.Direction.BOTH,
                OneWay.direction(Map.of("highway", "residential")));
    }

    @Test
    void bikeExemptionsAllowBothDirections() {
        assertEquals(OneWay.Direction.BOTH,
                OneWay.direction(Map.of("highway", "residential", "oneway", "yes", "oneway:bicycle", "no")));
        assertEquals(OneWay.Direction.BOTH,
                OneWay.direction(Map.of("highway", "residential", "oneway", "yes", "cycleway", "opposite_lane")));
    }

    @Test
    void roundaboutsAreOneWay() {
        assertEquals(OneWay.Direction.FORWARD,
                OneWay.direction(Map.of("highway", "residential", "junction", "roundabout")));
    }
}