package com.vaahanam.carpool.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record BookRideRequest(@NotNull @Min(1) Integer seats) {
}
