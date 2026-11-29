package com.Mihael.saferoute;

import java.util.Random;

public class Benchmark {

    private static final String FILE = "../saferoute-data/city-roads.osm";

    public static void main(String[] args) throws Exception {
        String file = args.length > 0 ? args[0] : FILE;
        Graph graph = OsmLoader.load(file);
        Random random = new Random(42);
        int n = graph.nodeCount();

        for (int i = 0; i < 50; i++) {
            int a = random.nextInt(n);
            int b = random.nextInt(n);
            Router.shortestPath(graph, a, b);
            Router.astar(graph, a, b);
        }

        int tested = 0;
        int unreachable = 0;
        boolean allEqual = true;
        long dijkstraNanos = 0;
        long astarNanos = 0;
        long dijkstraSettled = 0;
        long astarSettled = 0;

        for (int i = 0; i < 200; i++) {
            int a = random.nextInt(n);
            int b = random.nextInt(n);

            long t0 = System.nanoTime();
            Router.Route d = Router.shortestPath(graph, a, b);
            long t1 = System.nanoTime();
            Router.Route s = Router.astar(graph, a, b);
            long t2 = System.nanoTime();

            if (d == null || s == null) {
                unreachable++;
                continue;
            }
            tested++;
            dijkstraNanos += t1 - t0;
            astarNanos += t2 - t1;
            dijkstraSettled += d.settled();
            astarSettled += s.settled();
            if (Math.abs(d.meters() - s.meters()) > 0.001) {
                allEqual = false;
            }
        }

        System.out.println("pairs tested: " + tested + " (not connected, skipped: " + unreachable + ")");
        System.out.printf("Dijkstra: avg %d settled nodes, avg %.2f ms%n",
                dijkstraSettled / tested, dijkstraNanos / 1_000_000.0 / tested);
        System.out.printf("A*:       avg %d settled nodes, avg %.2f ms%n",
                astarSettled / tested, astarNanos / 1_000_000.0 / tested);
        System.out.println("same distances: " + allEqual);
    }
}