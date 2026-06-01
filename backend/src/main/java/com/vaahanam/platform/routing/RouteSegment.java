package com.vaahanam.platform.routing;

public record RouteSegment(
        double distanceMeters,
        int durationSeconds,
        String profile
) {

    public double distanceKm() {
        return distanceMeters / 1000.0;
    }

    public int durationMinutes() {
        return Math.max(1, (int) Math.ceil(durationSeconds / 60.0));
    }
}
