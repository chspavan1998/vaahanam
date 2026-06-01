package com.vaahanam.platform.routing;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.vaahanam.platform.config.RoutingProperties;
import com.vaahanam.providers.core.GeoPoint;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Locale;

@Slf4j
@Component
@RequiredArgsConstructor
public class OsrmClient {

    private final RoutingProperties routingProperties;
    private final RestClient restClient = RestClient.create();
    private final ObjectMapper objectMapper = new ObjectMapper();

    public RouteSegment route(GeoPoint from, GeoPoint to) {
        return route(from, to, routingProperties.drivingProfile());
    }

    public RouteSegment route(GeoPoint from, GeoPoint to, String profile) {
        String coordinates = String.format(Locale.US, "%f,%f;%f,%f",
                from.lng(), from.lat(), to.lng(), to.lat());
        String url = routingProperties.osrmBaseUrl()
                + "/route/v1/" + profile + "/" + coordinates
                + "?overview=false&steps=false";

        try {
            String body = restClient.get()
                    .uri(url)
                    .retrieve()
                    .body(String.class);

            JsonNode root = objectMapper.readTree(body);
            if (!"Ok".equals(root.path("code").asText())) {
                log.warn("OSRM returned non-Ok for {} -> {}", from, to);
                return fallback(from, to, profile);
            }

            JsonNode route = root.path("routes").get(0);
            double distanceMeters = route.path("distance").asDouble();
            int durationSeconds = (int) Math.ceil(route.path("duration").asDouble());
            return new RouteSegment(distanceMeters, durationSeconds, profile);
        } catch (Exception ex) {
            log.warn("OSRM request failed, using haversine fallback: {}", ex.getMessage());
            return fallback(from, to, profile);
        }
    }

    private RouteSegment fallback(GeoPoint from, GeoPoint to, String profile) {
        double km = com.vaahanam.platform.geo.GeoUtils.haversineKm(
                from.lat(), from.lng(), to.lat(), to.lng());
        int durationSeconds = (int) Math.ceil((km / 22.0) * 3600);
        return new RouteSegment(km * 1000, durationSeconds, profile + "-fallback");
    }
}
