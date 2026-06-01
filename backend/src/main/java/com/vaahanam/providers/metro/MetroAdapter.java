package com.vaahanam.providers.metro;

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
public class MetroAdapter implements RideProviderAdapter {

    @Override
    public String code() {
        return "HYDERABAD_METRO";
    }

    @Override
    public boolean supports(GeoPoint from, GeoPoint to) {
        return isInHyderabad(from) && isInHyderabad(to);
    }

    @Override
    public FareEstimate estimate(RideRequest req) {
        double distanceKm = FareHeuristics.distanceKm(req.from(), req.to());
        int stations = Math.max(2, (int) Math.ceil(distanceKm * 2));
        BigDecimal fare = BigDecimal.valueOf(Math.min(60, 10 + stations * 5L));
        return new FareEstimate(
                code(),
                "METRO",
                fare,
                fare,
                Math.max(8, (int) (distanceKm * 3)),
                false,
                "Hyderabad Metro estimated ticket"
        );
    }

    @Override
    public BookingHandoff book(RideRequest req, User user) {
        String ref = "METRO-" + UUID.randomUUID();
        String url = "https://tsavaari.telangana.gov.in/";
        return new BookingHandoff(
                "DEEPLINK",
                url,
                ref,
                "Open TSavaari to purchase metro ticket (stage-and-hand-off MVP)"
        );
    }

    @Override
    public BookingStatus status(String externalRef) {
        return new BookingStatus(externalRef, "STAGED", "Metro ticket hand-off staged");
    }

    private boolean isInHyderabad(GeoPoint point) {
        return point.lat() >= 17.2 && point.lat() <= 17.6
                && point.lng() >= 78.2 && point.lng() <= 78.6;
    }
}
