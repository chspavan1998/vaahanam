package com.vaahanam.providers.core;

import com.vaahanam.platform.geo.GeoUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class FareHeuristics {

    private FareHeuristics() {
    }

    public static double distanceKm(GeoPoint from, GeoPoint to) {
        return GeoUtils.haversineKm(from.lat(), from.lng(), to.lat(), to.lng());
    }

    public static int etaMinutes(double distanceKm) {
        return Math.max(3, (int) Math.ceil((distanceKm / 22.0) * 60));
    }

    public static BigDecimal estimateFare(double distanceKm, double baseFare, double perKm, double surge) {
        double raw = (baseFare + (distanceKm * perKm)) * surge;
        return BigDecimal.valueOf(raw).setScale(0, RoundingMode.HALF_UP);
    }
}
