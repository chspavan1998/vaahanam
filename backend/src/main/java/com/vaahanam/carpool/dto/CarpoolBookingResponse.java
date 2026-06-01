package com.vaahanam.carpool.dto;

import com.vaahanam.platform.enums.CarpoolBookingStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;
import java.util.UUID;

public record CarpoolBookingResponse(
        UUID id,
        UUID rideId,
        UUID riderId,
        Integer seats,
        CarpoolBookingStatus status,
        Instant createdAt
) {
}
