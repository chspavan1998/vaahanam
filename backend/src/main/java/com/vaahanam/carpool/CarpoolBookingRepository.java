package com.vaahanam.carpool;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface CarpoolBookingRepository extends JpaRepository<CarpoolBooking, UUID> {
}
