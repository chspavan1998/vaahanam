package com.vaahanam.carpool;

import com.vaahanam.carpool.dto.BookRideRequest;
import com.vaahanam.carpool.dto.CarpoolBookingResponse;
import com.vaahanam.carpool.dto.CarpoolRideResponse;
import com.vaahanam.carpool.dto.HostRideRequest;
import com.vaahanam.carpool.dto.RateRideRequest;
import com.vaahanam.identity.User;
import com.vaahanam.identity.UserRepository;
import com.vaahanam.platform.config.CarpoolProperties;
import com.vaahanam.platform.enums.CarpoolBookingStatus;
import com.vaahanam.platform.enums.VehicleType;
import com.vaahanam.platform.exception.BadRequestException;
import com.vaahanam.platform.exception.ResourceNotFoundException;
import com.vaahanam.platform.geo.GeoUtils;
import com.vaahanam.platform.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CarpoolService {

    private final CarpoolRideRepository carpoolRideRepository;
    private final CarpoolBookingRepository carpoolBookingRepository;
    private final RatingRepository ratingRepository;
    private final UserRepository userRepository;
    private final SecurityUtils securityUtils;
    private final CarpoolProperties carpoolProperties;

    @Transactional
    public CarpoolRideResponse hostRide(HostRideRequest request) {
        User host = userRepository.findById(securityUtils.currentUserId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        var origin = GeoUtils.point(request.originLat(), request.originLng());
        var destination = GeoUtils.point(request.destinationLat(), request.destinationLng());
        var routeLine = GeoUtils.line(new double[][]{
                {request.originLat(), request.originLng()},
                {request.destinationLat(), request.destinationLng()}
        });

        CarpoolRide ride = CarpoolRide.builder()
                .host(host)
                .origin(origin)
                .destination(destination)
                .routeLine(routeLine)
                .departTime(request.departTime())
                .departWindowMinutes(request.departWindowMinutes() != null ? request.departWindowMinutes() : 15)
                .recurringDays(request.recurringDays())
                .seatsTotal(request.seatsTotal())
                .seatsAvailable(request.seatsTotal())
                .pricePerSeat(request.pricePerSeat())
                .vehicleType(request.vehicleType() != null ? request.vehicleType() : VehicleType.CAR)
                .notes(request.notes())
                .build();

        carpoolRideRepository.save(ride);
        return toRideResponse(ride);
    }

    @Transactional(readOnly = true)
    public List<CarpoolRideResponse> search(double fromLat, double fromLng, double toLat, double toLng) {
        return carpoolRideRepository.searchByRouteOverlap(
                        fromLat, fromLng, toLat, toLng, carpoolProperties.detourThresholdMeters()
                ).stream()
                .map(this::toRideResponse)
                .toList();
    }

    @Transactional
    public CarpoolBookingResponse bookRide(UUID rideId, BookRideRequest request) {
        CarpoolRide ride = carpoolRideRepository.findById(rideId)
                .orElseThrow(() -> new ResourceNotFoundException("Ride not found"));

        User rider = userRepository.findById(securityUtils.currentUserId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (ride.getHost().getId().equals(rider.getId())) {
            throw new BadRequestException("Cannot book your own ride");
        }
        if (ride.getSeatsAvailable() < request.seats()) {
            throw new BadRequestException("Not enough seats available");
        }

        ride.setSeatsAvailable(ride.getSeatsAvailable() - request.seats());
        carpoolRideRepository.save(ride);

        CarpoolBooking booking = CarpoolBooking.builder()
                .ride(ride)
                .rider(rider)
                .seats(request.seats())
                .status(CarpoolBookingStatus.CONFIRMED)
                .build();

        carpoolBookingRepository.save(booking);
        return toBookingResponse(booking);
    }

    @Transactional
    public void rateRide(UUID rideId, RateRideRequest request) {
        CarpoolRide ride = carpoolRideRepository.findById(rideId)
                .orElseThrow(() -> new ResourceNotFoundException("Ride not found"));

        User rater = userRepository.findById(securityUtils.currentUserId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (ratingRepository.existsByRaterIdAndRideId(rater.getId(), rideId)) {
            throw new BadRequestException("You already rated this ride");
        }

        Rating rating = Rating.builder()
                .rater(rater)
                .ride(ride)
                .stars(request.stars())
                .comment(request.comment())
                .build();

        ratingRepository.save(rating);
    }

    private CarpoolRideResponse toRideResponse(CarpoolRide ride) {
        return new CarpoolRideResponse(
                ride.getId(),
                ride.getHost().getId(),
                ride.getHost().getDisplayName(),
                GeoUtils.lat(ride.getOrigin()),
                GeoUtils.lng(ride.getOrigin()),
                GeoUtils.lat(ride.getDestination()),
                GeoUtils.lng(ride.getDestination()),
                ride.getDepartTime(),
                ride.getDepartWindowMinutes(),
                ride.getRecurringDays(),
                ride.getSeatsTotal(),
                ride.getSeatsAvailable(),
                ride.getPricePerSeat(),
                ride.getVehicleType(),
                ride.getNotes()
        );
    }

    private CarpoolBookingResponse toBookingResponse(CarpoolBooking booking) {
        return new CarpoolBookingResponse(
                booking.getId(),
                booking.getRide().getId(),
                booking.getRider().getId(),
                booking.getSeats(),
                booking.getStatus(),
                booking.getCreatedAt()
        );
    }
}
