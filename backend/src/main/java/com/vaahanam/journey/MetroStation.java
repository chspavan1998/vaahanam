package com.vaahanam.journey;

import com.vaahanam.providers.core.GeoPoint;

public record MetroStation(String name, double lat, double lng) {

    public GeoPoint toGeoPoint() {
        return new GeoPoint(lat, lng);
    }
}
