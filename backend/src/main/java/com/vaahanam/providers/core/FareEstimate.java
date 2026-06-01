package com.vaahanam.providers.core;

import java.math.BigDecimal;

public record FareEstimate(
        String provider,
        String vehicleClass,
        BigDecimal lowFare,
        BigDecimal highFare,
        int etaMinutes,
        boolean exact,
        String label
) {
}
