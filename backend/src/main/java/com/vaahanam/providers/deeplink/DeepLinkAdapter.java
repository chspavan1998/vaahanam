package com.vaahanam.providers.deeplink;

import com.vaahanam.identity.User;
import com.vaahanam.providers.core.BookingHandoff;
import com.vaahanam.providers.core.BookingStatus;
import com.vaahanam.providers.core.FareEstimate;
import com.vaahanam.providers.core.FareHeuristics;
import com.vaahanam.providers.core.GeoPoint;
import com.vaahanam.providers.core.RideProviderAdapter;
import com.vaahanam.providers.core.RideRequest;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

public class DeepLinkAdapter implements RideProviderAdapter {

    private final String providerCode;
    private final double baseFare;
    private final double perKm;
    private final double surge;

    public DeepLinkAdapter() {
        this("DEEPLINK", 40, 12, 1.0);
    }

    public DeepLinkAdapter(String providerCode, double baseFare, double perKm, double surge) {
        this.providerCode = providerCode;
        this.baseFare = baseFare;
        this.perKm = perKm;
        this.surge = surge;
    }

    @Override
    public String code() {
        return providerCode;
    }

    @Override
    public boolean supports(GeoPoint from, GeoPoint to) {
        return true;
    }

    @Override
    public FareEstimate estimate(RideRequest req) {
        double distanceKm = req.route() != null
                ? req.route().distanceKm()
                : FareHeuristics.distanceKm(req.from(), req.to());
        int etaMinutes = req.route() != null
                ? req.route().durationMinutes()
                : FareHeuristics.etaMinutes(distanceKm);
        BigDecimal fare = FareHeuristics.estimateFare(distanceKm, baseFare, perKm, surge);
        BigDecimal low = fare.multiply(BigDecimal.valueOf(0.9)).setScale(0, RoundingMode.HALF_UP);
        BigDecimal high = fare.multiply(BigDecimal.valueOf(1.15)).setScale(0, RoundingMode.HALF_UP);

        return new FareEstimate(
                providerCode,
                req.vehicleClass() != null ? req.vehicleClass() : "ECONOMY",
                low,
                high,
                etaMinutes,
                false,
                "Estimated fare (link Rapido for live quotes)"
        );
    }

    @Override
    public BookingHandoff book(RideRequest req, User user) {
        String ref = UUID.randomUUID().toString();
        return new BookingHandoff(
                "DEEPLINK",
                buildDeepLink(providerCode, req),
                ref,
                "Open " + providerCode + " to confirm booking"
        );
    }

    @Override
    public BookingStatus status(String externalRef) {
        return new BookingStatus(externalRef, "HANDED_OFF", "Awaiting confirmation in provider app");
    }

    protected String buildDeepLink(String provider, RideRequest req) {
        return switch (provider) {
            case "UBER" -> String.format(
                    "uber://?action=setPickup&pickup[latitude]=%f&pickup[longitude]=%f&dropoff[latitude]=%f&dropoff[longitude]=%f",
                    req.from().lat(), req.from().lng(), req.to().lat(), req.to().lng()
            );
            case "OLA" -> String.format(
                    "ola://app/launch?lat=%f&lng=%f&drop_lat=%f&drop_lng=%f",
                    req.from().lat(), req.from().lng(), req.to().lat(), req.to().lng()
            );
            case "RAPIDO" -> String.format(
                    "rapido://book?pickupLat=%f&pickupLng=%f&dropLat=%f&dropLng=%f",
                    req.from().lat(), req.from().lng(), req.to().lat(), req.to().lng()
            );
            default -> "https://maps.google.com/?saddr="
                    + encode(req.from().lat() + "," + req.from().lng())
                    + "&daddr="
                    + encode(req.to().lat() + "," + req.to().lng());
        };
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
