package com.Mihael.saferoute;

import java.util.Random;

public class ProfileReport {

    private static final String FILE = "../saferoute-data/city-roads.osm";

    public static void main(String[] args) throws Exception {
        String file = args.length > 0 ? args[0] : FILE;
        Graph graph = OsmLoader.load(file);
        Random random = new Random(7);
        int n = graph.nodeCount();

        int tested = 0;
        int different = 0;
        double extraSum = 0;
        double penaltyFastest = 0;
        double penaltySafest = 0;

        for (int attempt = 0; attempt < 5000 && tested < 200; attempt++) {
            int a = random.nextInt(n);
            int b = random.nextInt(n);
            if (graph.straightLine(a, b) < 1000) {
                continue;
            }
            Router.Route fastest = Router.astar(graph, a, b, Profile.FASTEST);
            Router.Route safest = Router.astar(graph, a, b, Profile.SAFEST);
            if (fastest == null || safest == null) {
                continue;
            }
            tested++;
            if (!fastest.nodes().equals(safest.nodes())) {
                different++;
            }
            extraSum += (safest.meters() / fastest.meters() - 1) * 100;
            penaltyFastest += graph.averagePenalty(fastest.nodes());
            penaltySafest += graph.averagePenalty(safest.nodes());
        }

        System.out.println("pairs tested: " + tested);
        System.out.printf("routes that differ: %.0f%%%n", 100.0 * different / tested);
        System.out.printf("average extra distance of safest: %+.1f%%%n", extraSum / tested);
        System.out.printf("average penalty per meter: fastest %.2f, safest %.2f%n",
                penaltyFastest / tested, penaltySafest / tested);
    }
}