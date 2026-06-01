package com.vaahanam.providers.rapido.dto;

import java.time.Instant;

public record RapidoLinkStatusResponse(
        boolean linked,
        String rapidoUserId,
        Instant expiresAt,
        boolean hasSessionHeaders,
        String message
) {
}
