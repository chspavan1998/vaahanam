package com.vaahanam.providers.core;

public record BookingHandoff(
        String type,
        String url,
        String externalRef,
        String message
) {
}
