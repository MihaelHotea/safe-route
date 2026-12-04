package com.Mihael.saferoute;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class RoadScorer {

    private static final Set<String> UNPAVED = Set.of(
            "unpaved", "gravel", "fine_gravel", "dirt", "ground", "grass", "sand", "mud", "earth");

    private static final Set<String> ROUGH = Set.of(
            "cobblestone", "sett", "unhewn_cobblestone");

    private static final List<String> LANE_KEYS = List.of(
            "cycleway", "cycleway:left", "cycleway:right", "cycleway:both");

    private static final Pattern LEADING_NUMBER = Pattern.compile("^\\d+");

    public static double penalty(Map<String, String> tags) {
        double penalty = basePenalty(tags.get("highway"));
        penalty = Math.max(1.0, penalty * laneFactor(tags) * speedFactor(tags));

        String surface = tags.getOrDefault("surface", "");
        if (UNPAVED.contains(surface)) {
            penalty *= 1.5;
        } else if (ROUGH.contains(surface)) {
            penalty *= 1.2;
        }
        return penalty;
    }

    private static double basePenalty(String highway) {
        return switch (highway) {
            case "cycleway" -> 1.0;
            case "living_street" -> 1.1;
            case "residential" -> 1.2;
            case "path", "footway", "pedestrian", "track" -> 1.3;
            case "service" -> 1.4;
            case "unclassified" -> 1.5;
            case "tertiary", "tertiary_link" -> 1.8;
            case "secondary", "secondary_link" -> 2.5;
            case "primary", "primary_link" -> 3.5;
            default -> 2.0;
        };
    }

    private static double speedFactor(Map<String, String> tags) {
        String value = tags.get("maxspeed");
        if (value == null) {
            return 1.0;
        }
        Matcher matcher = LEADING_NUMBER.matcher(value.trim());
        if (!matcher.find()) {
            return 1.0;
        }
        int kmh = Integer.parseInt(matcher.group());
        if (kmh >= 70) {
            return 1.5;
        }
        if (kmh >= 50) {
            return 1.2;
        }
        if (kmh <= 30) {
            return 0.9;
        }
        return 1.0;
    }

    private static double laneFactor(Map<String, String> tags) {
        double factor = 1.0;
        for (String key : LANE_KEYS) {
            String value = tags.get(key);
            if (value == null) {
                continue;
            }
            if (value.equals("track")) {
                factor = Math.min(factor, 0.5);
            } else if (value.equals("lane") || value.equals("share_busway")) {
                factor = Math.min(factor, 0.7);
            }
        }
        return factor;
    }
}