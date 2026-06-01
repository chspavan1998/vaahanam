package com.vaahanam.journey;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface JourneyRepository extends JpaRepository<Journey, UUID> {

    @Query("SELECT j FROM Journey j LEFT JOIN FETCH j.legs WHERE j.id = :id AND j.user.id = :userId")
    Optional<Journey> findByIdAndUserIdWithLegs(@Param("id") UUID id, @Param("userId") UUID userId);
}
