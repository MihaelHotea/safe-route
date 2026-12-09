package com.Mihael.saferoute;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
public class GraphConfig {

    @Bean
    public RoutePlanner routePlanner(@Value("${saferoute.data.path}") String path) throws Exception {
        Graph graph = OsmLoader.load(path);
        return new RoutePlanner(graph);
    }
}