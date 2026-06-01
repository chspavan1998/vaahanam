package com.vaahanam.platform.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "vaahanam.routing")
public record RoutingProperties(
        String osrmBaseUrl,
        String drivingProfile
) {
}
