package com.vaahanam.platform.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "vaahanam.jwt")
public record JwtProperties(
        String secret,
        long accessTokenExpiryMinutes,
        long refreshTokenExpiryDays
) {
}
