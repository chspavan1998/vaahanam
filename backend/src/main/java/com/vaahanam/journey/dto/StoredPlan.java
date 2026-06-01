package com.vaahanam.journey.dto;

import com.vaahanam.platform.enums.LegMode;
import com.vaahanam.platform.routing.RouteSegment;
import com.vaahanam.providers.core.FareEstimate;
import com.vaahanam.providers.core.GeoPoint;

import java.math.BigDecimal;
import java.util.UUID;

public record StoredPlan(
        UUID planId,
        GeoPoint origin,
        GeoPoint destination,
        java.util.List<StoredLeg> legs,
        BigDecimal totalFareLow,
        BigDecimal totalFareHigh,
        int totalMinutes,
        double totalDistanceMeters,
        String optionType
) {

    public record StoredLeg(
            int seq,
            LegMode mode,
            String providerCode,
            GeoPoint from,
            GeoPoint to,
            FareEstimate estimate,
            RouteSegment route
    ) {
    }
}
