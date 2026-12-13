package com.Mihael.saferoute;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Set;

@RestController
public class HazardController {

    private static final Set<String> TYPES = Set.of(
            "pothole", "blocked_lane", "construction", "dangerous_crossing", "broken_glass", "other");
    private static final int MAX_REPORTS_PER_DAY = 20;
    private static final double DUPLICATE_RADIUS_METERS = 25;
    public record HazardRequest(Double lat, Double lon, String type, String description) {
    }

    private final HazardRepository repository;
    private final HazardRefresher refresher;

    public HazardController(HazardRepository repository, HazardRefresher refresher) {
        this.repository = repository;
        this.refresher = refresher;
    }

    @GetMapping("/api/hazards")
    public List<HazardRepository.Hazard> list() {
        return repository.findActive();
    }

    @PostMapping("/api/hazards")
    @ResponseStatus(HttpStatus.CREATED)
    public HazardRepository.Hazard create(@RequestBody HazardRequest request,
                                          @AuthenticationPrincipal Jwt jwt) {
        if (request.lat() == null || request.lon() == null
                || request.lat() < -90 || request.lat() > 90
                || request.lon() < -180 || request.lon() > 180) {
            throw bad("lat and lon are required and must be valid coordinates");
        }
        if (request.type() == null || !TYPES.contains(request.type())) {
            throw bad("type must be one of " + TYPES);
        }
        String description = request.description() == null ? null : request.description().trim();
        if (description != null && description.length() > 300) {
            throw bad("description is too long (max 300 characters)");
        }
        if (description != null && description.isEmpty()) {
            description = null;
        }

        long userId = Long.parseLong(jwt.getSubject());
        if (repository.countByUserSince(userId, 24) >= MAX_REPORTS_PER_DAY) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "You can report at most " + MAX_REPORTS_PER_DAY + " hazards per day");
        }
        if (repository.existsActiveNearby(request.type(), request.lat(), request.lon(), DUPLICATE_RADIUS_METERS)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This hazard was already reported nearby");
        }

        HazardRepository.Hazard saved =
                repository.create(request.type(), description, request.lat(), request.lon(), 30, userId);
        refresher.refresh();
        return saved;
    }

    private static ResponseStatusException bad(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
