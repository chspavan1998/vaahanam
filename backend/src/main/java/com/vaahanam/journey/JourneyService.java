package com.vaahanam.journey;

import com.vaahanam.identity.User;
import com.vaahanam.identity.UserRepository;
import com.vaahanam.journey.dto.CreateJourneyRequest;
import com.vaahanam.journey.dto.JourneyPlanResponse;
import com.vaahanam.journey.dto.JourneyResponse;
import com.vaahanam.journey.dto.JourneySuggestResponse;
import com.vaahanam.journey.dto.PlanJourneyRequest;
import com.vaahanam.journey.dto.StoredPlan;
import com.vaahanam.platform.enums.JourneyState;
import com.vaahanam.platform.enums.LegMode;
import com.vaahanam.platform.enums.LegState;
import com.vaahanam.platform.exception.BadRequestException;
import com.vaahanam.platform.exception.ResourceNotFoundException;
import com.vaahanam.platform.geo.GeoUtils;
import com.vaahanam.platform.routing.OsrmClient;
import com.vaahanam.platform.routing.RouteSegment;
import com.vaahanam.platform.security.SecurityUtils;
import com.vaahanam.providers.core.BookingHandoff;
import com.vaahanam.providers.core.GeoPoint;
import com.vaahanam.providers.core.RideProviderAdapter;
import com.vaahanam.providers.core.RideRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class JourneyService {

    private final JourneyRepository journeyRepository;
    private final JourneyLegRepository journeyLegRepository;
    private final UserRepository userRepository;
    private final ItinerarySuggestionService itinerarySuggestionService;
    private final OsrmClient osrmClient;
    private final List<RideProviderAdapter> adapters;
    private final SecurityUtils securityUtils;

    public JourneySuggestResponse suggest(PlanJourneyRequest request) {
        return itinerarySuggestionService.suggest(request);
    }

    public JourneyPlanResponse plan(PlanJourneyRequest request) {
        return itinerarySuggestionService.bestPlan(request);
    }

    @Transactional
    public JourneyResponse create(CreateJourneyRequest request) {
        StoredPlan plan = itinerarySuggestionService.consumePlan(request.planId());
        if (plan == null) {
            throw new BadRequestException("Plan not found or expired — please plan again");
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
                .build();

        journeyRepository.save(journey);

        for (StoredPlan.StoredLeg plannedLeg : plan.legs()) {
            JourneyLeg leg = JourneyLeg.builder()
                    .journey(journey)
                    .seq(plannedLeg.seq())
                    .mode(plannedLeg.mode())
                    .providerCode(plannedLeg.providerCode())
                    .fromPoint(GeoUtils.point(plannedLeg.from().lat(), plannedLeg.from().lng()))
                    .toPoint(GeoUtils.point(plannedLeg.to().lat(), plannedLeg.to().lng()))
                    .fare(plannedLeg.estimate().lowFare())
                    .etaMinutes(plannedLeg.estimate().etaMinutes())
                    .legState(LegState.PENDING)
                    .build();
            journeyLegRepository.save(leg);
        }

        return get(journey.getId());
    }

    @Transactional
    public JourneyResponse start(UUID journeyId) {
        Journey journey = loadOwnedJourney(journeyId);
        if (journey.getState() != JourneyState.PLANNED) {
            throw new BadRequestException("Journey cannot be started from state " + journey.getState());
        }

        journey.setState(JourneyState.LEG1_RIDE);
        journey.setStartedAt(Instant.now());

        List<JourneyLeg> legs = journeyLegRepository.findByJourneyIdOrderBySeqAsc(journeyId);
        if (!legs.isEmpty()) {
            JourneyLeg first = legs.getFirst();
            first.setLegState(LegState.ACTIVE);
            journeyLegRepository.save(first);
        }

        journeyRepository.save(journey);
        return get(journeyId);
    }

    @Transactional(readOnly = true)
    public JourneyResponse get(UUID journeyId) {
        Journey journey = loadOwnedJourney(journeyId);
        List<JourneyLeg> legs = journeyLegRepository.findByJourneyIdOrderBySeqAsc(journeyId);
        return toResponse(journey, legs);
    }

    @Transactional
    public JourneyResponse advance(UUID journeyId) {
        Journey journey = loadOwnedJourney(journeyId);
        if (journey.getState() == JourneyState.COMPLETED || journey.getState() == JourneyState.CANCELLED) {
            throw new BadRequestException("Journey already finished");
        }

        List<JourneyLeg> legs = journeyLegRepository.findByJourneyIdOrderBySeqAsc(journeyId);
        JourneyLeg activeLeg = legs.stream()
                .filter(leg -> leg.getLegState() == LegState.ACTIVE || leg.getLegState() == LegState.HANDED_OFF)
                .findFirst()
                .orElseThrow(() -> new BadRequestException("No active leg to advance"));

        activeLeg.setLegState(LegState.COMPLETED);
        journeyLegRepository.save(activeLeg);

        JourneyLeg nextLeg = legs.stream()
                .filter(leg -> leg.getSeq() > activeLeg.getSeq() && leg.getLegState() == LegState.PENDING)
                .findFirst()
                .orElse(null);

        if (nextLeg == null) {
            journey.setState(JourneyState.COMPLETED);
            journey.setCompletedAt(Instant.now());
        } else {
            nextLeg.setLegState(LegState.ACTIVE);
            journeyLegRepository.save(nextLeg);
            journey.setState(mapStateForLeg(nextLeg));
        }

        journeyRepository.save(journey);
        return get(journeyId);
    }

    @Transactional
    public JourneyResponse cancel(UUID journeyId) {
        Journey journey = loadOwnedJourney(journeyId);
        if (journey.getState() == JourneyState.COMPLETED) {
            throw new BadRequestException("Completed journey cannot be cancelled");
        }

        journey.setState(JourneyState.CANCELLED);
        journeyRepository.save(journey);

        List<JourneyLeg> legs = journeyLegRepository.findByJourneyIdOrderBySeqAsc(journeyId);
        for (JourneyLeg leg : legs) {
            if (leg.getLegState() != LegState.COMPLETED) {
                leg.setLegState(LegState.CANCELLED);
                journeyLegRepository.save(leg);
            }
        }

        return get(journeyId);
    }

    @Transactional
    public BookingHandoff bookLeg(UUID legId) {
        JourneyLeg leg = journeyLegRepository.findById(legId)
                .orElseThrow(() -> new ResourceNotFoundException("Leg not found"));

        Journey journey = leg.getJourney();
        if (!journey.getUser().getId().equals(securityUtils.currentUserId())) {
            throw new ResourceNotFoundException("Leg not found");
        }

        GeoPoint from = new GeoPoint(GeoUtils.lat(leg.getFromPoint()), GeoUtils.lng(leg.getFromPoint()));
        GeoPoint to = new GeoPoint(GeoUtils.lat(leg.getToPoint()), GeoUtils.lng(leg.getToPoint()));
        RouteSegment route = osrmClient.route(from, to);

        RideProviderAdapter adapter = adapters.stream()
                .filter(a -> a.code().equals(leg.getProviderCode()))
                .findFirst()
                .orElseThrow(() -> new BadRequestException("Provider not available: " + leg.getProviderCode()));

        RideRequest rideRequest = new RideRequest(
                from,
                to,
                leg.getMode() == LegMode.METRO ? "METRO" : "ECONOMY",
                route
        );

        BookingHandoff handoff = adapter.book(rideRequest, journey.getUser());
        leg.setHandoffUrl(handoff.url());
        leg.setExternalRef(handoff.externalRef());
        leg.setLegState(LegState.HANDED_OFF);
        journeyLegRepository.save(leg);

        return handoff;
    }

    private Journey loadOwnedJourney(UUID journeyId) {
        return journeyRepository.findByIdAndUserIdWithLegs(journeyId, securityUtils.currentUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Journey not found"));
    }

    private JourneyState mapStateForLeg(JourneyLeg leg) {
        return switch (leg.getSeq()) {
            case 1 -> JourneyState.LEG1_RIDE;
            case 2 -> JourneyState.METRO_LEG;
            case 3 -> JourneyState.LEG3_RIDE;
            default -> JourneyState.PLANNED;
        };
    }

    private JourneyResponse toResponse(Journey journey, List<JourneyLeg> legs) {
        return new JourneyResponse(
                journey.getId(),
                journey.getState(),
                GeoUtils.lat(journey.getOrigin()),
                GeoUtils.lng(journey.getOrigin()),
                GeoUtils.lat(journey.getDestination()),
                GeoUtils.lng(journey.getDestination()),
                journey.getTotalFare(),
                journey.getTotalMinutes(),
                journey.getStartedAt(),
                journey.getCompletedAt(),
                legs.stream()
                        .map(leg -> new JourneyResponse.LegResponse(
                                leg.getId(),
                                leg.getSeq(),
                                leg.getMode(),
                                leg.getProviderCode(),
                                GeoUtils.lat(leg.getFromPoint()),
                                GeoUtils.lng(leg.getFromPoint()),
                                GeoUtils.lat(leg.getToPoint()),
                                GeoUtils.lng(leg.getToPoint()),
                                leg.getFare(),
                                leg.getEtaMinutes(),
                                leg.getLegState(),
                                leg.getHandoffUrl()
                        ))
                        .toList()
        );
    }
}
