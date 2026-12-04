package com.Mihael.saferoute;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;

class RoadScorerTest {

    @Test
    void busyRoadsCostMoreThanQuietOnes() {
        double primary = RoadScorer.penalty(Map.of("highway", "primary"));
        double residential = RoadScorer.penalty(Map.of("highway", "residential"));
        double cycleway = RoadScorer.penalty(Map.of("highway", "cycleway"));

        assertTrue(primary > residential);
        assertTrue(residential > cycleway);
    }

    @Test
    void bikeLaneLowersThePenalty() {
        double plain = RoadScorer.penalty(Map.of("highway", "primary"));
        double withLane = RoadScorer.penalty(Map.of("highway", "primary", "cycleway", "lane"));

        assertTrue(withLane < plain);
    }

    @Test
    void penaltyIsNeverBelowOne() {
        double value = RoadScorer.penalty(Map.of("highway", "residential", "cycleway", "track"));

        assertTrue(value >= 1.0);
    }
    @Test
    void fastRoadsCostMore() {
        double plain = RoadScorer.penalty(Map.of("highway", "secondary"));
        double fast = RoadScorer.penalty(Map.of("highway", "secondary", "maxspeed", "70"));

        assertTrue(fast > plain);
    }

    @Test
    void unreadableMaxspeedIsIgnored() {
        double plain = RoadScorer.penalty(Map.of("highway", "residential"));
        double odd = RoadScorer.penalty(Map.of("highway", "residential", "maxspeed", "RO:urban"));

        assertTrue(plain == odd);
    }
}
