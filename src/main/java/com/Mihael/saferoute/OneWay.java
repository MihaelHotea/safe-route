package com.Mihael.saferoute;

import java.util.List;
import java.util.Map;

public class OneWay {
    public enum Direction{
        BOTH,
        FORWARD,
        BACKWARD
    }
    private static final List<String> LANE_KEYS=List.of(
            "cycleway","cycleway:left","cycleway.:right",
            "cycleway:both");

    public static Direction direction(Map<String,String> tags) {
        String bicycleRule = tags.get("oneway:bicycle");
        if ("no".equals(bicycleRule) || hasOppositeLane(tags)) {
            return Direction.BOTH;
        }
        String value = bicycleRule != null ? bicycleRule : tags.get("oneway");
        if (value == null) {
            return isRoundabout(tags) ? Direction.FORWARD : Direction.BOTH;
        }
        return switch (value)
        {
            case "yes","true","1" -> Direction.FORWARD;
            case "-1","reverse" -> Direction.BACKWARD;
            default -> Direction.BOTH;
        };
    }

    private static boolean hasOppositeLane(Map<String,String> tags)
    {
        for(String key: LANE_KEYS)
        {
            String value=tags.get(key);
            if(value != null && value.startsWith("opposite"))
            {
                return true;
            }

        }
        return false;
    }

    private static boolean isRoundabout(Map<String,String> tags)
    {
        String junction=tags.get("junction");
        return "roundabout".equals(junction) || "circular".equals(junction);
    }
}
