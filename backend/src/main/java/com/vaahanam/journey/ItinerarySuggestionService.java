package com.vaahanam.journey;

import com.vaahanam.journey.dto.JourneyPlanResponse;
import com.vaahanam.journey.dto.JourneySuggestResponse;
import com.vaahanam.journey.dto.PlanJourneyRequest;
import com.vaahanam.journey.dto.StoredPlan;
import com.vaahanam.platform.enums.LegMode;
import com.vaahanam.platform.geo.GeoUtils;
import com.vaahanam.platform.routing.OsrmClient;
import com.vaahanam.platform.routing.RouteSegment;
import com.vaahanam.pricing.PriceCompareService;
import com.vaahanam.providers.core.FareEstimate;
import com.vaahanam.providers.core.GeoPoint;
import com.vaahanam.providers.core.RideProviderAdapter;
import com.vaahanam.providers.core.RideRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
@RequiredArgsConstructor
public class ItinerarySuggestionService {

    private static final double MIN_RIDE_LEG_KM = 0.3;

    private final OsrmClient osrmClient;
    private final MetroRoutingService metroRoutingService;
    private final PriceCompareService priceCompareService;
    private final List<RideProviderAdapter> adapters;

    private final Map<UUID, StoredPlan> planCache = new ConcurrentHashMap<>();

    public JourneySuggestResponse suggest(PlanJourneyRequest request) {
        GeoPoint origin = new GeoPoint(request.originLat(), request.originLng());
        GeoPoint destination = new GeoPoint(request.destinationLat(), request.destinationLng());

        List<JourneySuggestResponse.JourneyOption> options = new ArrayList<>();
        options.add(buildDirectOption(origin, destination, request.preferredProvider()));

        if (metroRoutingService.shouldUseMetro(origin, destination)) {
            options.add(buildMultimodalOption(origin, destination, request.preferredProvider()));
        }

        JourneySuggestResponse.JourneyOption recommended = options.stream()
                .filter(o -> "RIDE_METRO_RIDE".equals(o.type()))
                .findFirst()
                .orElse(options.stream()
                        .min(Comparator
                                .comparing(JourneySuggestResponse.JourneyOption::totalFareLow)
                                .thenComparing(JourneySuggestResponse.JourneyOption::totalMinutes))
                        .orElse(null));

        if (recommended != null) {
            UUID recommendedId = recommended.planId();
            options = options.stream()
                    .map(o -> new JourneySuggestResponse.JourneyOption(
                            o.planId(), o.type(), o.label(), o.totalDistanceMeters(), o.totalMinutes(),
                            o.totalFareLow(), o.totalFareHigh(),
                            o.planId().equals(recommendedId),
                            o.legs()
                    ))
                    .sorted(Comparator.comparing(JourneySuggestResponse.JourneyOption::recommended).reversed()
                            .thenComparing(JourneySuggestResponse.JourneyOption::totalFareLow))
                    .toList();
        }

        return new JourneySuggestResponse(options);
    }

    /** Prefer ride + metro + ride for session automation flows. */
    public JourneyPlanResponse bestMultimodalPlan(PlanJourneyRequest request) {
        JourneySuggestResponse suggest = suggest(request);
        JourneySuggestResponse.JourneyOption multimodal = suggest.options().stream()
                .filter(o -> "RIDE_METRO_RIDE".equals(o.type()))
                .findFirst()
                .orElse(null);

        JourneySuggestResponse.JourneyOption option = multimodal != null
                ? multimodal
                : suggest.options().stream()
                        .filter(JourneySuggestResponse.JourneyOption::recommended)
                        .findFirst()
                        .orElse(suggest.options().getFirst());

        return toPlanResponse(request, option);
    }

    public JourneyPlanResponse bestPlan(PlanJourneyRequest request) {
        JourneySuggestResponse suggest = suggest(request);
        JourneySuggestResponse.JourneyOption option = suggest.options().stream()
                .filter(JourneySuggestResponse.JourneyOption::recommended)
                .findFirst()
                .orElse(suggest.options().getFirst());
        return toPlanResponse(request, option);
    }

    private JourneyPlanResponse toPlanResponse(PlanJourneyRequest request, JourneySuggestResponse.JourneyOption option) {
        StoredPlan stored = planCache.get(option.planId());
        if (stored == null) {
            throw new IllegalStateException("Plan cache miss");
        }

        return new JourneyPlanResponse(
                option.planId(),
                option.type(),
                request.originLat(),
                request.originLng(),
                request.destinationLat(),
                request.destinationLng(),
                option.legs().stream()
                        .map(leg -> new JourneyPlanResponse.PlannedLeg(
                                leg.seq(),
                                leg.mode(),
                                leg.providerCode(),
                                leg.fromLat(),
                                leg.fromLng(),
                                leg.toLat(),
                                leg.toLng(),
                                leg.distanceMeters(),
                                leg.durationMinutes(),
                                leg.fareLow(),
                                leg.fareHigh(),
                                leg.exact(),
                                leg.fareLabel()
                        ))
                        .toList(),
                option.totalFareLow(),
                option.totalFareHigh(),
                option.totalMinutes(),
                option.totalDistanceMeters()
        );
    }

    public StoredPlan consumePlan(UUID planId) {
        StoredPlan plan = planCache.remove(planId);
        if (plan == null) {
            return null;
        }
        return plan;
    }

    private JourneySuggestResponse.JourneyOption buildDirectOption(
            GeoPoint origin,
            GeoPoint destination,
            String preferredProvider
    ) {
        RouteSegment route = osrmClient.route(origin, destination);
        FareEstimate fare = bestRideEstimate(origin, destination, route, preferredProvider);

        List<StoredPlan.StoredLeg> storedLegs = List.of(
                storedLeg(1, LegMode.RIDE, fare, origin, destination, route)
        );

        UUID planId = UUID.randomUUID();
        StoredPlan plan = new StoredPlan(
                planId, origin, destination, storedLegs,
                fare.lowFare(), fare.highFare(), fare.etaMinutes(),
                route.distanceMeters(), "DIRECT"
        );
        planCache.put(planId, plan);

        return toOption(plan, "DIRECT", "Direct ride (fastest road route)");
    }

    private JourneySuggestResponse.JourneyOption buildMultimodalOption(
            GeoPoint origin,
            GeoPoint destination,
            String preferredProvider
    ) {
        MetroRoutingService.MetroRoute metroRoute = metroRoutingService.planRoute(origin, destination);
        GeoPoint metroEntry = metroRoute.entry().toGeoPoint();
        GeoPoint metroExit = metroRoute.exit().toGeoPoint();

        List<StoredPlan.StoredLeg> storedLegs = new ArrayList<>();
        List<JourneySuggestResponse.SuggestedLeg> legs = new ArrayList<>();
        BigDecimal totalLow = BigDecimal.ZERO;
        BigDecimal totalHigh = BigDecimal.ZERO;
        int totalMinutes = 0;
        double totalDistance = 0;
        int seq = 1;

        if (GeoUtils.haversineKm(origin.lat(), origin.lng(), metroEntry.lat(), metroEntry.lng()) > MIN_RIDE_LEG_KM) {
            RouteSegment legRoute = osrmClient.route(origin, metroEntry);
            FareEstimate fare = bestRideEstimate(origin, metroEntry, legRoute, preferredProvider);
            storedLegs.add(storedLeg(seq, LegMode.RIDE, fare, origin, metroEntry, legRoute));
            legs.add(toSuggestedLeg(seq++, LegMode.RIDE, fare, origin, metroEntry, legRoute));
            totalLow = totalLow.add(fare.lowFare());
            totalHigh = totalHigh.add(fare.highFare());
            totalMinutes += fare.etaMinutes();
            totalDistance += legRoute.distanceMeters();
        }

        RouteSegment metroSegment = osrmClient.route(metroEntry, metroExit);
        FareEstimate metroFare = metroEstimate(metroEntry, metroExit);
        int metroMinutes = Math.max(metroFare.etaMinutes(), metroSegment.durationMinutes());
        FareEstimate metroWithTime = new FareEstimate(
                metroFare.provider(), metroFare.vehicleClass(),
                metroFare.lowFare(), metroFare.highFare(),
                metroMinutes, metroFare.exact(), metroFare.label()
        );
        storedLegs.add(storedLeg(seq, LegMode.METRO, metroWithTime, metroEntry, metroExit, metroSegment));
        legs.add(toSuggestedLeg(seq++, LegMode.METRO, metroWithTime, metroEntry, metroExit, metroSegment));
        totalLow = totalLow.add(metroWithTime.lowFare());
        totalHigh = totalHigh.add(metroWithTime.highFare());
        totalMinutes += metroMinutes;
        totalDistance += metroSegment.distanceMeters();

        if (GeoUtils.haversineKm(metroExit.lat(), metroExit.lng(), destination.lat(), destination.lng()) > MIN_RIDE_LEG_KM) {
            RouteSegment legRoute = osrmClient.route(metroExit, destination);
            FareEstimate fare = bestRideEstimate(metroExit, destination, legRoute, preferredProvider);
            storedLegs.add(storedLeg(seq, LegMode.RIDE, fare, metroExit, destination, legRoute));
            legs.add(toSuggestedLeg(seq, LegMode.RIDE, fare, metroExit, destination, legRoute));
            totalLow = totalLow.add(fare.lowFare());
            totalHigh = totalHigh.add(fare.highFare());
            totalMinutes += fare.etaMinutes();
            totalDistance += legRoute.distanceMeters();
        }

        UUID planId = UUID.randomUUID();
        StoredPlan plan = new StoredPlan(
                planId, origin, destination, storedLegs,
                totalLow, totalHigh, totalMinutes, totalDistance, "RIDE_METRO_RIDE"
        );
        planCache.put(planId, plan);

        return new JourneySuggestResponse.JourneyOption(
                planId,
                "RIDE_METRO_RIDE",
                "Ride + Metro + Ride (often cheaper for long trips)",
                totalDistance,
                totalMinutes,
                totalLow,
                totalHigh,
                false,
                legs
        );
    }

    private JourneySuggestResponse.JourneyOption toOption(StoredPlan plan, String type, String label) {
        return new JourneySuggestResponse.JourneyOption(
                plan.planId(),
                type,
                label,
                plan.totalDistanceMeters(),
                plan.totalMinutes(),
                plan.totalFareLow(),
                plan.totalFareHigh(),
                false,
                plan.legs().stream()
                        .map(leg -> toSuggestedLeg(
                                leg.seq(), leg.mode(), leg.estimate(),
                                leg.from(), leg.to(), leg.route()))
                        .toList()
        );
    }

    private JourneySuggestResponse.SuggestedLeg toSuggestedLeg(
            int seq,
            LegMode mode,
            FareEstimate estimate,
            GeoPoint from,
            GeoPoint to,
            RouteSegment route
    ) {
        return new JourneySuggestResponse.SuggestedLeg(
                seq,
                mode,
                estimate.provider(),
                from.lat(),
                from.lng(),
                to.lat(),
                to.lng(),
                route.distanceMeters(),
                route.durationMinutes(),
                estimate.lowFare(),
                estimate.highFare(),
                estimate.exact(),
                estimate.label()
        );
    }

    private FareEstimate bestRideEstimate(
            GeoPoint from,
            GeoPoint to,
            RouteSegment route,
            String preferredProvider
    ) {
        RideRequest request = new RideRequest(from, to, "ECONOMY", route);
        List<FareEstimate> estimates = priceCompareService.compareSegment(request).stream()
                .filter(e -> !"HYDERABAD_METRO".equals(e.provider()))
                .toList();

        if (estimates.isEmpty()) {
            throw new IllegalStateException("No ride estimates for segment");
        }
        if (preferredProvider != null) {
            return estimates.stream()
                    .filter(e -> e.provider().equalsIgnoreCase(preferredProvider))
                    .findFirst()
                    .orElse(estimates.getFirst());
        }
        return estimates.getFirst();
    }

    private FareEstimate metroEstimate(GeoPoint from, GeoPoint to) {
        RouteSegment route = osrmClient.route(from, to);
        return adapters.stream()
                .filter(a -> a.code().equals("HYDERABAD_METRO"))
                .findFirst()
                .orElseThrow()
                .estimate(new RideRequest(from, to, "METRO", route));
    }

    private StoredPlan.StoredLeg storedLeg(
            int seq,
            LegMode mode,
            FareEstimate estimate,
            GeoPoint from,
            GeoPoint to,
            RouteSegment route
    ) {
        return new StoredPlan.StoredLeg(seq, mode, estimate.provider(), from, to, estimate, route);
    }
}
