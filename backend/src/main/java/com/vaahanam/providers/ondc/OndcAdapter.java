package com.vaahanam.providers.ondc;

import com.vaahanam.identity.User;
import com.vaahanam.providers.core.BookingHandoff;
import com.vaahanam.providers.core.BookingStatus;
import com.vaahanam.providers.core.FareEstimate;
import com.vaahanam.providers.core.FareHeuristics;
import com.vaahanam.providers.core.GeoPoint;
import com.vaahanam.providers.core.RideProviderAdapter;
import com.vaahanam.providers.core.RideRequest;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.UUID;

@Component
public class OndcAdapter implements RideProviderAdapter {

    @Override
    public String code() {
        return "ONDC";
    }

    @Override
    public boolean supports(GeoPoint from, GeoPoint to) {
        // Hyderabad MVP coverage heuristic
        return isInHyderabad(from) && isInHyderabad(to);
    }

    @Override
    public FareEstimate estimate(RideRequest req) {
        double distanceKm = FareHeuristics.distanceKm(req.from(), req.to());
        BigDecimal fare = FareHeuristics.estimateFare(distanceKm, 35, 11, 0.95);
        return new FareEstimate(
                code(),
                "AUTO",
                fare,
                fare,
                FareHeuristics.etaMinutes(distanceKm),
                false,
                "ONDC quote (stub — integrate Beckn in V1)"
        );
    }

    @Override
    public BookingHandoff book(RideRequest req, User user) {
        String ref = "ONDC-" + UUID.randomUUID();
        return new BookingHandoff(
                "INAPP",
                null,
                ref,
                "ONDC in-app booking stub — integrate Beckn BAP in V1"
        );
    }

    @Override
    public BookingStatus status(String externalRef) {
        return new BookingStatus(externalRef, "CONFIRMED", "ONDC booking stub");
    }

    private boolean isInHyderabad(GeoPoint point) {
        return point.lat() >= 17.2 && point.lat() <= 17.6
                && point.lng() >= 78.2 && point.lng() <= 78.6;
    }
}
