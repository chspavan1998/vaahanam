package com.vaahanam.carpool;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface RatingRepository extends JpaRepository<Rating, UUID> {

    boolean existsByRaterIdAndRideId(UUID raterId, UUID rideId);
}
