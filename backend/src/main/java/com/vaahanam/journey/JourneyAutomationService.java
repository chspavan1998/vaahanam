package com.vaahanam.journey;

import com.vaahanam.identity.User;
import com.vaahanam.identity.UserRepository;
import com.vaahanam.journey.dto.AutomationManifestResponse;
import com.vaahanam.journey.dto.ClientLegQuoteRequest;
import com.vaahanam.journey.dto.PlanJourneyRequest;
import com.vaahanam.journey.dto.SessionJourneyResponse;
import com.vaahanam.journey.dto.StartSessionJourneyRequest;
import com.vaahanam.journey.dto.StoredPlan;
import com.vaahanam.platform.enums.AutomationAction;
import com.vaahanam.platform.enums.JourneyState;
import com.vaahanam.platform.enums.LegMode;
import com.vaahanam.platform.enums.LegState;
import com.vaahanam.platform.enums.QuoteSource;
import com.vaahanam.platform.exception.BadRequestException;
import com.vaahanam.platform.exception.ResourceNotFoundException;
import com.vaahanam.platform.geo.GeoUtils;
import com.vaahanam.platform.routing.OsrmClient;
import com.vaahanam.platform.routing.RouteSegment;
import com.vaahanam.platform.security.SecurityUtils;
import com.vaahanam.providers.core.GeoPoint;
import com.vaahanam.providers.deeplink.DeepLinkAdapter;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class JourneyAutomationService {

    private static final String RAPIDO_HOME = "https://m.rapido.bike/home";
    private static final DeepLinkAdapter RAPIDO_DEEPLINK = new DeepLinkAdapter("RAPIDO", 25, 8, 1.0);

    private final JourneyRepository journeyRepository;
    private final JourneyLegRepository journeyLegRepository;
    private final UserRepository userRepository;
    private final ItinerarySuggestionService itinerarySuggestionService;
    private final OsrmClient osrmClient;
    private final SecurityUtils securityUtils;

    @Value("${vaahanam.public-base-url:http://localhost:8080}")
    private String publicBaseUrl;

    @Transactional
    public SessionJourneyResponse startSessionJourney(StartSessionJourneyRequest request) {
        PlanJourneyRequest planRequest = new PlanJourneyRequest(
                request.originLat(),
                request.originLng(),
                request.destinationLat(),
                request.destinationLng(),
                "RAPIDO"
        );

        var best = itinerarySuggestionService.bestMultimodalPlan(planRequest);
        StoredPlan plan = itinerarySuggestionService.consumePlan(best.planId());
        if (plan == null) {
            throw new BadRequestException("Plan expired — try again");
        }

        User user = userRepository.findById(securityUtils.currentUserId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        Journey journey = Journey.builder()
                .user(user)
                .origin(GeoUtils.point(plan.origin().lat(), plan.origin().lng()))
                .destination(GeoUtils.point(plan.destination().lat(), plan.destination().lng()))
                .state(JourneyState.PLANNED)
                .totalFare(plan.totalFareLow())
                .totalMinutes(plan.totalMinutes())
                .planType(plan.optionType())
                .clientSession(true)
                .rapidoSessionReady(false)
                .build();
        journeyRepository.save(journey);

        int rideLegIndex = 0;
        for (StoredPlan.StoredLeg planned : plan.legs()) {
            boolean rideLeg = planned.mode() == LegMode.RIDE;
            boolean automationEligible = false;
            if (rideLeg) {
                rideLegIndex++;
                automationEligible = rideLegIndex > 1;
            }

            QuoteSource quoteSource = planned.mode() == LegMode.METRO
                    ? QuoteSource.METRO
                    : QuoteSource.PLANNING_ESTIMATE;

            JourneyLeg leg = JourneyLeg.builder()
                    .journey(journey)
                    .seq(planned.seq())
                    .mode(planned.mode())
                    .providerCode(planned.providerCode())
                    .fromPoint(GeoUtils.point(planned.from().lat(), planned.from().lng()))
                    .toPoint(GeoUtils.point(planned.to().lat(), planned.to().lng()))
                    .fare(planned.estimate().lowFare())
                    .etaMinutes(planned.estimate().etaMinutes())
                    .legState(LegState.PENDING)
                    .quoteSource(quoteSource)
                    .fareExact(planned.mode() == LegMode.METRO && planned.estimate().exact())
                    .automationEligible(automationEligible)
                    .build();
            journeyLegRepository.save(leg);
        }

        journey.setState(JourneyState.LEG1_RIDE);
        journey.setStartedAt(Instant.now());
        List<JourneyLeg> legs = journeyLegRepository.findByJourneyIdOrderBySeqAsc(journey.getId());
        if (!legs.isEmpty()) {
            legs.getFirst().setLegState(LegState.ACTIVE);
            journeyLegRepository.save(legs.getFirst());
        }
        journeyRepository.save(journey);

        String sessionUrl = sessionUrlFor(journey.getId());
        return new SessionJourneyResponse(journey.getId(), sessionUrl, manifest(journey.getId()));
    }

    @Transactional(readOnly = true)
    public AutomationManifestResponse manifest(UUID journeyId) {
        Journey journey = loadOwned(journeyId);
        List<JourneyLeg> legs = journeyLegRepository.findByJourneyIdOrderBySeqAsc(journeyId);

        JourneyLeg active = legs.stream()
                .filter(l -> l.getLegState() == LegState.ACTIVE || l.getLegState() == LegState.HANDED_OFF)
                .findFirst()
                .orElse(null);

        boolean firstRideBooked = legs.stream()
                .anyMatch(l -> l.getMode() == LegMode.RIDE
                        && l.getLegState() == LegState.COMPLETED
                        && l.getSeq() == firstRideSeq(legs));

        AutomationAction action = resolveAction(journey, active, firstRideBooked);
        AutomationManifestResponse.ActiveLegStep activeStep = active != null
                ? toActiveStep(active, journey)
                : null;

        return new AutomationManifestResponse(
                journey.getId(),
                journey.getPlanType(),
                journey.isRapidoSessionReady(),
                firstRideBooked,
                action,
                activeStep,
                sessionUrlFor(journeyId),
                RAPIDO_HOME,
                legs.stream().map(this::toLegSummary).toList()
        );
    }

    @Transactional
    public AutomationManifestResponse markRapidoSessionReady(UUID journeyId) {
        Journey journey = loadOwned(journeyId);
        journey.setRapidoSessionReady(true);
        journeyRepository.save(journey);
        return manifest(journeyId);
    }

    @Transactional
    public AutomationManifestResponse submitClientQuote(UUID legId, ClientLegQuoteRequest request) {
        JourneyLeg leg = loadOwnedLeg(legId);
        if (leg.getMode() != LegMode.RIDE) {
            throw new BadRequestException("Client Rapido quotes apply to ride legs only");
        }

        leg.setFare(request.fareLow());
        leg.setFareExact(request.exact());
        leg.setQuoteSource(QuoteSource.CLIENT_RAPIDO_SESSION);
        journeyLegRepository.save(leg);
        recalculateJourneyTotal(leg.getJourney().getId());

        return manifest(leg.getJourney().getId());
    }

    @Transactional
    public AutomationManifestResponse markLegHandedOff(UUID legId) {
        JourneyLeg leg = loadOwnedLeg(legId);
        GeoPoint from = geo(leg.getFromPoint());
        GeoPoint to = geo(leg.getToPoint());
        RouteSegment route = osrmClient.route(from, to);
        String url = RAPIDO_DEEPLINK.book(
                new com.vaahanam.providers.core.RideRequest(from, to, "ECONOMY", route),
                leg.getJourney().getUser()
        ).url();

        leg.setHandoffUrl(url);
        leg.setLegState(LegState.HANDED_OFF);
        journeyLegRepository.save(leg);
        return manifest(leg.getJourney().getId());
    }

    @Transactional
    public AutomationManifestResponse completeLeg(UUID legId) {
        JourneyLeg leg = loadOwnedLeg(legId);
        if (leg.getLegState() == LegState.COMPLETED) {
            return manifest(leg.getJourney().getId());
        }

        leg.setLegState(LegState.COMPLETED);
        journeyLegRepository.save(leg);

        Journey journey = leg.getJourney();
        List<JourneyLeg> legs = journeyLegRepository.findByJourneyIdOrderBySeqAsc(journey.getId());

        JourneyLeg next = legs.stream()
                .filter(l -> l.getSeq() > leg.getSeq() && l.getLegState() == LegState.PENDING)
                .findFirst()
                .orElse(null);

        if (next == null) {
            journey.setState(JourneyState.COMPLETED);
            journey.setCompletedAt(Instant.now());
        } else {
            next.setLegState(LegState.ACTIVE);
            journeyLegRepository.save(next);
            journey.setState(mapStateForLeg(next));
        }
        journeyRepository.save(journey);

        return manifest(journey.getId());
    }

    private AutomationAction resolveAction(Journey journey, JourneyLeg active, boolean firstRideBooked) {
        if (journey.getState() == JourneyState.COMPLETED || journey.getState() == JourneyState.CANCELLED) {
            return AutomationAction.JOURNEY_COMPLETE;
        }
        if (!journey.isRapidoSessionReady()) {
            return AutomationAction.WAIT_RAPIDO_LOGIN;
        }
        if (active == null) {
            return AutomationAction.JOURNEY_COMPLETE;
        }
        if (active.getMode() == LegMode.METRO) {
            return AutomationAction.OPEN_METRO;
        }
        if (active.getMode() == LegMode.RIDE) {
            if (active.getQuoteSource() != QuoteSource.CLIENT_RAPIDO_SESSION || !active.isFareExact()) {
                return AutomationAction.FETCH_RAPIDO_QUOTE;
            }
            if (active.getLegState() == LegState.ACTIVE) {
                return AutomationAction.OPEN_RAPIDO_BOOKING;
            }
            return AutomationAction.NONE;
        }
        return AutomationAction.NONE;
    }

    private AutomationManifestResponse.ActiveLegStep toActiveStep(JourneyLeg leg, Journey journey) {
        GeoPoint from = geo(leg.getFromPoint());
        GeoPoint to = geo(leg.getToPoint());
        RouteSegment route = osrmClient.route(from, to);
        String handoff = leg.getHandoffUrl();
        if (handoff == null && leg.getMode() == LegMode.RIDE) {
            handoff = RAPIDO_DEEPLINK.book(
                    new com.vaahanam.providers.core.RideRequest(from, to, "ECONOMY", route),
                    journey.getUser()
            ).url();
        }

        return new AutomationManifestResponse.ActiveLegStep(
                leg.getId(),
                leg.getSeq(),
                leg.getMode(),
                leg.getProviderCode(),
                from.lat(),
                from.lng(),
                to.lat(),
                to.lng(),
                "Pickup",
                "Drop",
                leg.isAutomationEligible(),
                handoff
        );
    }

    private AutomationManifestResponse.LegSummary toLegSummary(JourneyLeg leg) {
        return new AutomationManifestResponse.LegSummary(
                leg.getId(),
                leg.getSeq(),
                leg.getMode(),
                leg.getProviderCode(),
                leg.getLegState().name(),
                leg.getFare(),
                leg.isFareExact(),
                leg.isAutomationEligible()
        );
    }

    private int firstRideSeq(List<JourneyLeg> legs) {
        return legs.stream()
                .filter(l -> l.getMode() == LegMode.RIDE)
                .mapToInt(JourneyLeg::getSeq)
                .min()
                .orElse(1);
    }

    private JourneyState mapStateForLeg(JourneyLeg leg) {
        return switch (leg.getSeq()) {
            case 1 -> JourneyState.LEG1_RIDE;
            case 2 -> JourneyState.METRO_LEG;
            case 3 -> JourneyState.LEG3_RIDE;
            default -> JourneyState.PLANNED;
        };
    }

    private void recalculateJourneyTotal(UUID journeyId) {
        Journey journey = loadOwned(journeyId);
        List<JourneyLeg> legs = journeyLegRepository.findByJourneyIdOrderBySeqAsc(journeyId);
        var total = legs.stream()
                .map(JourneyLeg::getFare)
                .filter(f -> f != null)
                .reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add);
        journey.setTotalFare(total);
        journeyRepository.save(journey);
    }

    private String sessionUrlFor(UUID journeyId) {
        return publicBaseUrl + "/ride/session?journeyId=" + journeyId;
    }

    private Journey loadOwned(UUID journeyId) {
        return journeyRepository.findByIdAndUserIdWithLegs(journeyId, securityUtils.currentUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Journey not found"));
    }

    private JourneyLeg loadOwnedLeg(UUID legId) {
        JourneyLeg leg = journeyLegRepository.findById(legId)
                .orElseThrow(() -> new ResourceNotFoundException("Leg not found"));
        if (!leg.getJourney().getUser().getId().equals(securityUtils.currentUserId())) {
            throw new ResourceNotFoundException("Leg not found");
        }
        return leg;
    }

    private static GeoPoint geo(org.locationtech.jts.geom.Point point) {
        return new GeoPoint(GeoUtils.lat(point), GeoUtils.lng(point));
    }
}
