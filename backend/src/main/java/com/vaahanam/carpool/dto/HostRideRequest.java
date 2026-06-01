package com.vaahanam.carpool.dto;

import com.vaahanam.platform.enums.VehicleType;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalTime;

public record HostRideRequest(
        @NotNull @DecimalMin("-90.0") @DecimalMax("90.0") Double originLat,
        @NotNull @DecimalMin("-180.0") @DecimalMax("180.0") Double originLng,
        @NotNull @DecimalMin("-90.0") @DecimalMax("90.0") Double destinationLat,
        @NotNull @DecimalMin("-180.0") @DecimalMax("180.0") Double destinationLng,
        @NotNull LocalTime departTime,
        @Min(1) Integer departWindowMinutes,
        String recurringDays,
        @NotNull @Min(1) Integer seatsTotal,
        @NotNull BigDecimal pricePerSeat,
        VehicleType vehicleType,
        String notes
) {
}
