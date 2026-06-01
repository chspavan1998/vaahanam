package com.vaahanam.providers.rapido.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record RapidoOtpVerifyRequest(
        @NotBlank
        @Pattern(regexp = "^\\d{10}$", message = "mobile must be 10 digits")
        String mobile,
        @NotBlank
        @Pattern(regexp = "^\\d{4,6}$", message = "otp must be 4-6 digits")
        String otp
) {
}
