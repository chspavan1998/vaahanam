package com.vaahanam.identity.dto;

import java.util.UUID;

public record AuthResponse(
        UUID userId,
        String phone,
        String displayName,
        String accessToken,
        String refreshToken,
        String tokenType
) {
}
