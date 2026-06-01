package com.vaahanam.journey.dto;

import com.vaahanam.platform.enums.LegMode;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record JourneyPlanResponse(
        UUID planId,
        String optionType,
        double fromLat,
        double fromLng,
        double toLat,
        double toLng,
        List<PlannedLeg> legs,
        BigDecimal totalFareLow,
        BigDecimal totalFareHigh,
        int totalMinutes,
        double totalDistanceMeters
) {

    public record PlannedLeg(
            int seq,
            LegMode mode,
            String providerCode,
            double fromLat,
            double fromLng,
            double toLat,
            double toLng,
            double distanceMeters,
            int durationMinutes,
            BigDecimal fareLow,
            BigDecimal fareHigh,
            boolean exact,
            String fareLabel
    ) {
    }
}
