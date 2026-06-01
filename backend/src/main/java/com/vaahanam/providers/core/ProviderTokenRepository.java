package com.vaahanam.providers.core;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ProviderTokenRepository extends JpaRepository<ProviderToken, UUID> {

    Optional<ProviderToken> findByUserIdAndProviderCode(UUID userId, String providerCode);
}
