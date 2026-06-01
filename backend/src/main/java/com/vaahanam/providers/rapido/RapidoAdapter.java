package com.vaahanam.providers.rapido;

import com.vaahanam.identity.User;
import com.vaahanam.providers.core.BookingHandoff;
import com.vaahanam.providers.core.BookingStatus;
import com.vaahanam.providers.core.FareEstimate;
import com.vaahanam.providers.core.GeoPoint;
import com.vaahanam.providers.core.RideProviderAdapter;
import com.vaahanam.providers.core.RideRequest;
import com.vaahanam.providers.deeplink.DeepLinkAdapter;
import org.springframework.stereotype.Component;

@Component
public class RapidoAdapter implements RideProviderAdapter {

    private final DeepLinkAdapter planningEstimate = new DeepLinkAdapter("RAPIDO", 25.0, 8.0, 1.0);

    @Override
    public String code() {
        return "RAPIDO";
    }

    @Override
    public boolean supports(GeoPoint from, GeoPoint to) {
        return true;
    }

    @Override
    public FareEstimate estimate(RideRequest req) {
        FareEstimate estimate = planningEstimate.estimate(req);
        return new FareEstimate(
                code(),
                estimate.vehicleClass(),
                estimate.lowFare(),
                estimate.highFare(),
                estimate.etaMinutes(),
                false,
                "Planning estimate — live Rapido fare in booking session"
        );
    }

    @Override
    public BookingHandoff book(RideRequest req, User user) {
        return planningEstimate.book(req, user);
    }

    @Override
    public BookingStatus status(String externalRef) {
        return planningEstimate.status(externalRef);
    }
}
