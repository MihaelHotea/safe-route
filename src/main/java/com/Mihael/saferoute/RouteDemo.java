package com.Mihael.saferoute;

public class RouteDemo {
    private static final String FILE="../saferoute-data/city-roads.osm";
    private static final double START_LAT = 46.7694;
    private static final double START_LON = 23.5899;
    private static final double END_LAT = 46.7869;
    private static final double END_LON = 23.5855;

    public static void main(String[] args) throws Exception{
        String file=args.length>0 ? args[0]: FILE;
        Graph graph=OsmLoader.load(file);
        int start=graph.nearestNode(START_LAT,START_LON);
        int end=graph.nearestNode(END_LAT,END_LON);
        System.out.printf("start snapped %.0f m away, end snapped %.0f m away%n",
                graph.distanceFrom(START_LAT, START_LON, start),
                graph.distanceFrom(END_LAT, END_LON, end));
        long t0=System.nanoTime();
        Router.Route route=Router.shortestPath(graph,start,end);
        double ms=(System.nanoTime() - t0)/1_000_000.0;
        if(route==null) {
            System.out.println("No route found (the two points are not connected)");
        }
        System.out.printf("route: %.0f m, %d nodes, found in %.1f ms%n",
                route.meters(), route.nodes().size(), ms);
    }
}
