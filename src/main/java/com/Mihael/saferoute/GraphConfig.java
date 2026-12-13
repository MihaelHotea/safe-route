package com.Mihael.saferoute;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
public class GraphConfig {

    private static final Logger log = LoggerFactory.getLogger(GraphConfig.class);

    @Bean
    public RoutePlanner routePlanner(@Value("${saferoute.data.path}") String path,
                                     @Value("${saferoute.elevation.path:}") String elevationPath) throws Exception {
        Graph graph = OsmLoader.load(path);
        applyElevationIfAvailable(graph, elevationPath);
        return new RoutePlanner(graph);
    }

    /** Adds hills to the graph when an elevation folder exists. Without one, routes simply ignore hills. */
    static boolean applyElevationIfAvailable(Graph graph, String elevationPath) throws IOException {
        if (elevationPath == null || elevationPath.isBlank()) {
            log.info("No elevation folder configured: routes ignore hills");
            return false;
        }
        Path folder = Path.of(elevationPath);
        if (!Files.isDirectory(folder)) {
            log.warn("Elevation folder {} not found: routes ignore hills", folder.toAbsolutePath());
            return false;
        }
        ElevationModel model = ElevationModel.load(folder);
        if (model.isEmpty()) {
            log.warn("No .hgt files in {}: routes ignore hills", folder.toAbsolutePath());
            return false;
        }
        graph.applyElevation(model);
        log.info("Elevation applied from {} tile(s) in {}", model.tileCount(), folder.toAbsolutePath());
        return true;
    }
}