package com.Mihael.saferoute;
import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamReader;
import java.io.BufferedInputStream;
import java.io.FileInputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
public class OsmLoader {
    private static final Set<String> RIDEABLE=Set.of(
            "cycleway","path","track","living_street","residential",
            "service","unclassified","tertiary","tertiary_link","secondary",
            "secondary_link","primary","primary_link");

    public static Graph load(String file) throws Exception{
        Graph graph=new Graph();
        Map<Long,double[]> nodes=new HashMap<>();
        List<Long> wayNodes=new ArrayList<>();
        Map<String,String> tags=new HashMap<>();
        boolean inWay=false;
        try(InputStream in=new BufferedInputStream(new FileInputStream(file)))
        {
            XMLStreamReader xml=XMLInputFactory.newInstance().createXMLStreamReader(in);
            while(xml.hasNext())
            {
                int event=xml.next();
                if(event==XMLStreamConstants.START_ELEMENT)
                {
                    String name=xml.getLocalName();
                    if(name.equals("node"))
                    {
                        long id=Long.parseLong(xml.getAttributeValue(null,"id"));
                        double lat=Double.parseDouble(xml.getAttributeValue(null,"lat"));
                        double lon=Double.parseDouble(xml.getAttributeValue(null,"lon"));
                        nodes.put(id,new double[]{lat,lon});
                    }
                    else if( name.equals("way"))
                    {
                        inWay=true;
                        wayNodes.clear();
                        tags.clear();
                    }
                    else if (inWay && name.equals("nd"))
                    {
                        wayNodes.add(Long.parseLong(xml.getAttributeValue(null,"ref")));
                    }
                    else if(inWay && name.equals("tag"))
                    {
                        tags.put(xml.getAttributeValue(null,"k"),xml.getAttributeValue(null,"v"));
                    }
                }
                else if(event == XMLStreamConstants.END_ELEMENT && xml.getLocalName().equals("way"))
                {
                    inWay=false;
                    if(tags.containsKey("highway") && isRideable(tags)){
                        addWay(graph,nodes,wayNodes);
                    }
                }
            }
        }
        return graph;
    }
    private static void addWay(Graph graph,Map<Long,double[]> nodes,List<Long> wayNodes)
    {
        for(int i=0;i<wayNodes.size()-1;i++)
        {
            double[] from=nodes.get(wayNodes.get(i));
            double[] to=nodes.get(wayNodes.get(i+1));
            if(from == null || to == null)
                continue;
            int a=graph.nodeIndex(wayNodes.get(i),from[0],from[1]);
            int b=graph.nodeIndex(wayNodes.get(i+1),to[0],to[1]);
            graph.addRoad(a,b);

        }
    }

    private static boolean isRideable(Map<String,String> tags)
    {
        String type=tags.get("highway");
        String bicycle=tags.getOrDefault("bicycle","");
        if(bicycle.equals("no"))
        {
            return false;
        }
        if(type.equals("footway") || type.equals("pedestrian"))
            return bicycle.equals("yes") || bicycle.equals("designated");
        return RIDEABLE.contains(type);
    }
}
