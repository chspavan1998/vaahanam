package com.vaahanam.journey.dto;

import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record ClientLegQuoteRequest(
        @NotNull BigDecimal fareLow,
        @NotNull BigDecimal fareHigh,
        boolean exact,
        String serviceType,
        String label
) {
}
