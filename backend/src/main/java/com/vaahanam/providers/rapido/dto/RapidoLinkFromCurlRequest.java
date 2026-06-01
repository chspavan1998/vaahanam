package com.vaahanam.providers.rapido.dto;

import jakarta.validation.constraints.NotBlank;

public record RapidoLinkFromCurlRequest(
        @NotBlank String curl
) {
}
