package com.vaahanam.platform.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "vaahanam.pricing")
public record PricingProperties(int cacheSeconds) {
}
