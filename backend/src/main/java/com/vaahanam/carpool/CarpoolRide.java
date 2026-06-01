package com.vaahanam.carpool;

import com.vaahanam.identity.User;
import com.vaahanam.platform.enums.VehicleType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.locationtech.jts.geom.LineString;
import org.locationtech.jts.geom.Point;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalTime;
import java.util.UUID;

@Entity
@Table(name = "carpool_ride")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CarpoolRide {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "host_id", nullable = false)
    private User host;

    @Column(nullable = false, columnDefinition = "geometry(Point,4326)")
    private Point origin;

    @Column(nullable = false, columnDefinition = "geometry(Point,4326)")
    private Point destination;

    @Column(name = "route_line", nullable = false, columnDefinition = "geometry(LineString,4326)")
    private LineString routeLine;

    @Column(name = "depart_time", nullable = false)
    private LocalTime departTime;

    @Column(name = "depart_window_minutes", nullable = false)
    @Builder.Default
    private Integer departWindowMinutes = 15;

    @Column(name = "recurring_days", length = 20)
    private String recurringDays;

    @Column(name = "seats_total", nullable = false)
    private Integer seatsTotal;

    @Column(name = "seats_available", nullable = false)
    private Integer seatsAvailable;

    @Column(name = "price_per_seat", nullable = false, precision = 10, scale = 2)
    @Builder.Default
    private BigDecimal pricePerSeat = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(name = "vehicle_type", nullable = false, length = 20)
    @Builder.Default
    private VehicleType vehicleType = VehicleType.CAR;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @Column(nullable = false)
    @Builder.Default
    private Boolean active = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();
}
