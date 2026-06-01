package com.vaahanam.journey.dto;

import com.vaahanam.platform.enums.JourneyState;
import com.vaahanam.platform.enums.LegMode;
import com.vaahanam.platform.enums.LegState;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record JourneyResponse(
        UUID id,
        JourneyState state,
        double originLat,
        double originLng,
        double destinationLat,
        double destinationLng,
        BigDecimal totalFare,
        Integer totalMinutes,
        Instant startedAt,
        Instant completedAt,
        List<LegResponse> legs
) {

    public record LegResponse(
            UUID id,
            int seq,
            LegMode mode,
            String providerCode,
            double fromLat,
            double fromLng,
            double toLat,
            double toLng,
            BigDecimal fare,
            Integer etaMinutes,
            LegState legState,
            String handoffUrl
    ) {
    }
}
