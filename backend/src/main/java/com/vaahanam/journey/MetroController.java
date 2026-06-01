package com.vaahanam.journey;

import com.vaahanam.providers.core.GeoPoint;
import com.vaahanam.providers.metro.MetroAdapter;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/metro")
@RequiredArgsConstructor
public class MetroController {

    private final MetroAdapter metroAdapter;

    @PostMapping("/prepare")
    public Map<String, Object> prepare(@RequestBody Map<String, Double> request) {
        GeoPoint from = new GeoPoint(request.get("fromLat"), request.get("fromLng"));
        GeoPoint to = new GeoPoint(request.get("toLat"), request.get("toLng"));
        var handoff = metroAdapter.book(new com.vaahanam.providers.core.RideRequest(from, to, "METRO"), null);
        return Map.of(
                "type", handoff.type(),
                "url", handoff.url(),
                "externalRef", handoff.externalRef(),
                "message", handoff.message()
        );
    }
}
