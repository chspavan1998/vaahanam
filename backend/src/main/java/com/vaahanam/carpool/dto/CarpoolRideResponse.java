package com.vaahanam.carpool.dto;

import com.vaahanam.platform.enums.VehicleType;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.UUID;

public record CarpoolRideResponse(
        UUID id,
        UUID hostId,
        String hostName,
        double originLat,
        double originLng,
        double destinationLat,
        double destinationLng,
        LocalTime departTime,
        Integer departWindowMinutes,
        String recurringDays,
        Integer seatsTotal,
        Integer seatsAvailable,
        BigDecimal pricePerSeat,
        VehicleType vehicleType,
        String notes
) {
}
