package com.Mihael.saferoute;

import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamReader;
import java.io.BufferedInputStream;
import java.io.FileInputStream;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

public class TagCensus {

    private static final String FILE = "../saferoute-data/city-roads.osm";

    public static void main(String[] args) throws Exception {
        String file = args.length > 0 ? args[0] : FILE;
        Map<String, Integer> byType = new HashMap<>();
        Map<String, String> tags = new HashMap<>();
        boolean inWay = false;
        int rideable = 0;
        int withLane = 0;
        int withSurface = 0;
        int withMaxspeed = 0;
        int withLit = 0;

        try (InputStream in = new BufferedInputStream(new FileInputStream(file))) {
            XMLStreamReader xml = XMLInputFactory.newInstance().createXMLStreamReader(in);
            while (xml.hasNext()) {
                int event = xml.next();
                if (event == XMLStreamConstants.START_ELEMENT) {
                    String name = xml.getLocalName();
                    if (name.equals("way")) {
                        inWay = true;
                        tags.clear();
                    } else if (inWay && name.equals("tag")) {
                        tags.put(xml.getAttributeValue(null, "k"), xml.getAttributeValue(null, "v"));
                    }
                } else if (event == XMLStreamConstants.END_ELEMENT && xml.getLocalName().equals("way")) {
                    inWay = false;
                    if (!tags.containsKey("highway") || !OsmLoader.isRideable(tags)) {
                        continue;
                    }
                    rideable++;
                    byType.merge(tags.get("highway"), 1, Integer::sum);
                    if (hasLane(tags)) withLane++;
                    if (tags.containsKey("surface")) withSurface++;
                    if (tags.containsKey("maxspeed")) withMaxspeed++;
                    if (tags.containsKey("lit")) withLit++;
                }
            }
        }

        final int total = rideable;
        System.out.println("rideable ways: " + total);
        byType.entrySet().stream()
                .sorted((a, b) -> b.getValue() - a.getValue())
                .forEach(e -> System.out.printf("  %-14s %6d  (%.1f%%)%n",
                        e.getKey(), e.getValue(), 100.0 * e.getValue() / total));
        System.out.printf("with bike lane/track tag: %.1f%%%n", 100.0 * withLane / total);
        System.out.printf("with surface tag:         %.1f%%%n", 100.0 * withSurface / total);
        System.out.printf("with maxspeed tag:        %.1f%%%n", 100.0 * withMaxspeed / total);
        System.out.printf("with lit tag:             %.1f%%%n", 100.0 * withLit / total);
    }

    private static boolean hasLane(Map<String, String> tags) {
        for (String key : new String[]{"cycleway", "cycleway:left", "cycleway:right", "cycleway:both"}) {
            String value = tags.get(key);
            if (value != null && (value.equals("lane") || value.equals("track") || value.equals("share_busway"))) {
                return true;
            }
        }
        return false;
    }
}