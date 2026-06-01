package com.vaahanam.carpool;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface CarpoolRideRepository extends JpaRepository<CarpoolRide, UUID> {

    @Query(value = """
            SELECT cr.* FROM carpool_ride cr
            WHERE cr.active = TRUE
              AND cr.seats_available > 0
              AND ST_DWithin(
                    cr.route_line::geography,
                    ST_SetSRID(ST_MakePoint(:pickupLng, :pickupLat), 4326)::geography,
                    :detourMeters
                  )
              AND ST_DWithin(
                    cr.route_line::geography,
                    ST_SetSRID(ST_MakePoint(:dropLng, :dropLat), 4326)::geography,
                    :detourMeters
                  )
            ORDER BY cr.depart_time ASC
            LIMIT 50
            """, nativeQuery = true)
    List<CarpoolRide> searchByRouteOverlap(
            @Param("pickupLat") double pickupLat,
            @Param("pickupLng") double pickupLng,
            @Param("dropLat") double dropLat,
            @Param("dropLng") double dropLng,
            @Param("detourMeters") double detourMeters
    );
}
