package com.vaahanam.platform.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.TimeUnit;

@Configuration
@EnableCaching
public class CacheConfig {

    @Bean
    public CacheManager cacheManager(PricingProperties pricingProperties) {
        CaffeineCacheManager cacheManager = new CaffeineCacheManager("fareEstimates");
        cacheManager.setCaffeine(Caffeine.newBuilder()
                .expireAfterWrite(pricingProperties.cacheSeconds(), TimeUnit.SECONDS)
                .maximumSize(500));
        return cacheManager;
    }
}
