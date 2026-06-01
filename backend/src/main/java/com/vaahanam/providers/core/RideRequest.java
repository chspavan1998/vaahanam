package com.vaahanam.providers.core;

import com.vaahanam.platform.routing.RouteSegment;

public record RideRequest(
        GeoPoint from,
        GeoPoint to,
        String vehicleClass,
        RouteSegment route
) {
    public RideRequest(GeoPoint from, GeoPoint to, String vehicleClass) {
        this(from, to, vehicleClass, null);
    }
}
