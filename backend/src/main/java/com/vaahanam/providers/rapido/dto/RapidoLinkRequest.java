package com.vaahanam.providers.rapido.dto;

import java.util.Map;

public record RapidoLinkRequest(
        String accessToken,
        String rapidoUserId,
        Map<String, String> sessionHeaders
) {
}
