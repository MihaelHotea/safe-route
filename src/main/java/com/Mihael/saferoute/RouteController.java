package com.Mihael.saferoute;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@CrossOrigin(origins = "http://localhost:3000")
public class RouteController {

    private final RoutePlanner planner;

    public RouteController(RoutePlanner planner) {
        this.planner = planner;
    }

    @GetMapping("/api/route")
    public RoutePlanner.Result route(@RequestParam double fromLat,
                                     @RequestParam double fromLon,
                                     @RequestParam double toLat,
                                     @RequestParam double toLon,
                                     @RequestParam(defaultValue = "safest") String profile) {
        Profile parsed;
        try {
            parsed = Profile.valueOf(profile.toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "profile must be fastest or safest");
        }

        RoutePlanner.Result result;
        try {
            result = planner.plan(fromLat, fromLon, toLat, toLon, parsed);
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
        }
        if (result == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No route found");
        }
        return result;
    }
}