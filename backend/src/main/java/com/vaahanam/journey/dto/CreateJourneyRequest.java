package com.vaahanam.journey.dto;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record CreateJourneyRequest(@NotNull UUID planId) {
}
