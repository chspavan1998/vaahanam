package com.vaahanam.providers.rapido.dto;

import java.math.BigDecimal;
import java.util.List;

public record RapidoFareEstimateResponse(
        List<ServiceFare> services,
        String rawStatus
) {

    public record ServiceFare(
            String serviceType,
            String displayName,
            BigDecimal amount,
            int etaMinutes,
            boolean exact
    ) {
    }
}
