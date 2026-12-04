package com.Mihael.saferoute;

import java.sql.SQLOutput;

public class BuildGraph {
    private static final String FILE ="../saferoute-data/city-roads.osm";
    public static void main(String[] args) throws Exception{
        String file=args.length>0 ? args[0] : FILE;
        long start=System.currentTimeMillis();
        Graph graph=OsmLoader.load(file);
        long ms=System.currentTimeMillis() - start;
        System.out.println("nodes: " + graph.nodeCount());
        System.out.println("directed edges: " + graph.edgeCount());
        Graph.ComponentInfo parts = graph.components();
        System.out.println("connected parts: " + parts.count()
                + ", largest has " + parts.largest() + " of " + parts.total() + " nodes");
        System.out.println("loaded in "+ms + " ms");
    }
}
