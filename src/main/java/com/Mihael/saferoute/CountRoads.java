package com.Mihael.saferoute;
import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamReader;
import java.io.BufferedInputStream;
import java.io.FileInputStream;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
public class CountRoads {
    private static final String FILE="../saferoute-data/city-roads.osm";
    private static final Set<String> RIDEABLE = Set.of(
            "cycleway", "path", "track", "living_street", "residential", "service",
            "unclassified", "tertiary", "tertiary_link", "secondary", "secondary_link",
            "primary", "primary_link");
    public static void main(String[] args) throws Exception {
        String file = args.length > 0 ? args[0] : FILE;
        long roads = 0;
        long rideable = 0;
        long segments = 0;

        boolean inWay = false;
        int nodeRefs = 0;
        Map<String, String> tags = new HashMap<>();

        try (InputStream in = new BufferedInputStream(new FileInputStream(file))) {
            XMLStreamReader xml = XMLInputFactory.newInstance().createXMLStreamReader(in);
            while (xml.hasNext()) {
                int event = xml.next();
                if (event == XMLStreamConstants.START_ELEMENT) {
                    String name = xml.getLocalName();
                    if (name.equals("way")) {
                        inWay = true;
                        nodeRefs = 0;
                        tags.clear();
                    } else if (inWay && name.equals("nd")) {
                        nodeRefs++;
                    } else if (inWay && name.equals("tag")) {
                        tags.put(xml.getAttributeValue(null, "k"), xml.getAttributeValue(null, "v"));
                    }
                } else if (event == XMLStreamConstants.END_ELEMENT && xml.getLocalName().equals("way")) {
                    inWay = false;
                    if (tags.containsKey("highway")) {
                        roads++;
                        if (isRideable(tags)) {
                            rideable++;
                            segments += nodeRefs - 1;
                        }
                    }
                }
            }
        }
        System.out.println("highway ways: " + roads);
        System.out.println("rideable ways: " + rideable);
        System.out.println("rideable segments: " + segments);
    }

    private static boolean isRideable(Map<String,String> tags)
    {
        String type=tags.get("highway");
        String bicycle=tags.getOrDefault("bicycle","");
        if(bicycle.equals("no"))
            return false;
        if(type.equals("footway") || type.equals("pedestrian"))
            return bicycle.equals("yes") || bicycle.equals("designed");
        return RIDEABLE.contains(type);

    }
}
