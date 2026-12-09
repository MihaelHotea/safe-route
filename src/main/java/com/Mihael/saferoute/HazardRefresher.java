package com.Mihael.saferoute;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class HazardRefresher {

    private final HazardRepository repository;
    private final RoutePlanner planner;

    public HazardRefresher(HazardRepository repository, RoutePlanner planner) {
        this.repository = repository;
        this.planner = planner;
    }

    @Scheduled(fixedDelay = 60_000)
    public void refresh() {
        List<RoutePlanner.HazardPoint> points = repository.findActive().stream()
                .map(h -> new RoutePlanner.HazardPoint(h.lat(), h.lon(), h.type()))
                .toList();
        planner.updateHazards(points);
    }
}