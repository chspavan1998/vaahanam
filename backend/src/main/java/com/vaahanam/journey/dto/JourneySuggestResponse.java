package com.vaahanam.journey.dto;

import com.vaahanam.platform.enums.LegMode;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record JourneySuggestResponse(
        List<JourneyOption> options
) {

    public record JourneyOption(
            UUID planId,
            String type,
            String label,
            double totalDistanceMeters,
            int totalMinutes,
            BigDecimal totalFareLow,
            BigDecimal totalFareHigh,
            boolean recommended,
            List<SuggestedLeg> legs
    ) {
    }

    public record SuggestedLeg(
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
