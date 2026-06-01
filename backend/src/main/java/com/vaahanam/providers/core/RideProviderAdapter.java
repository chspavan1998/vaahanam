package com.vaahanam.providers.core;

import com.vaahanam.identity.User;

public interface RideProviderAdapter {

    String code();

    boolean supports(GeoPoint from, GeoPoint to);

    FareEstimate estimate(RideRequest req);

    BookingHandoff book(RideRequest req, User user);

    BookingStatus status(String externalRef);
}
