package com.vaahanam.platform.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "vaahanam.carpool")
public record CarpoolProperties(int detourThresholdMeters) {
}
