package com.vaahanam.journey;

import com.vaahanam.platform.enums.LegMode;
import com.vaahanam.platform.enums.LegState;
import com.vaahanam.platform.enums.QuoteSource;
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
import org.locationtech.jts.geom.Point;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "journey_leg")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JourneyLeg {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "journey_id", nullable = false)
    private Journey journey;

    @Column(nullable = false)
    private Integer seq;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private LegMode mode;

    @Column(name = "provider_code", length = 40)
    private String providerCode;

    @Column(name = "from_point", nullable = false, columnDefinition = "geometry(Point,4326)")
    private Point fromPoint;

    @Column(name = "to_point", nullable = false, columnDefinition = "geometry(Point,4326)")
    private Point toPoint;

    @Column(precision = 10, scale = 2)
    private BigDecimal fare;

    @Column(name = "eta_minutes")
    private Integer etaMinutes;

    @Enumerated(EnumType.STRING)
    @Column(name = "leg_state", nullable = false, length = 30)
    @Builder.Default
    private LegState legState = LegState.PENDING;

    @Column(name = "external_ref")
    private String externalRef;

    @Column(name = "handoff_url")
    private String handoffUrl;

    @Enumerated(EnumType.STRING)
    @Column(name = "quote_source", length = 30)
    private QuoteSource quoteSource;

    @Column(name = "fare_exact", nullable = false)
    @Builder.Default
    private boolean fareExact = false;

    @Column(name = "automation_eligible", nullable = false)
    @Builder.Default
    private boolean automationEligible = false;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();
}
