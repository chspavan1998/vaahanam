package com.vaahanam.providers.core;

public record BookingStatus(
        String externalRef,
        String state,
        String message
) {
}
