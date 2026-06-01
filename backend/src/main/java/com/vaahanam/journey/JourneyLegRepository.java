package com.vaahanam.journey;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface JourneyLegRepository extends JpaRepository<JourneyLeg, UUID> {

    List<JourneyLeg> findByJourneyIdOrderBySeqAsc(UUID journeyId);
}
