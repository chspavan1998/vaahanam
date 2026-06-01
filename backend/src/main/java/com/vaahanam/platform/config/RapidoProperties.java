package com.vaahanam.platform.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "vaahanam.rapido")
public record RapidoProperties(
        String baseUrl,
        String appId,
        String appVersion
) {
}
