package com.vaahanam.platform.config;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

import com.vaahanam.carpool.CarpoolRide;
import com.vaahanam.carpool.CarpoolRideRepository;
import com.vaahanam.identity.User;
import com.vaahanam.identity.UserRepository;
import com.vaahanam.platform.enums.VehicleType;
import com.vaahanam.platform.geo.GeoUtils;

import java.math.BigDecimal;
import java.time.LocalTime;

@Configuration
@Profile("local")
public class DataSeeder {

    @Bean
    @Transactional
    CommandLineRunner seedData(
            UserRepository userRepository,
            CarpoolRideRepository carpoolRideRepository,
            PasswordEncoder passwordEncoder
    ) {
        return args -> {
            if (userRepository.count() > 0) {
                return;
            }

            User host = userRepository.save(User.builder()
                    .phone("+919876543210")
                    .email("host@vaahanam.dev")
                    .displayName("Demo Host")
                    .passwordHash(passwordEncoder.encode("password123"))
                    .build());

            userRepository.save(User.builder()
                    .phone("+919876543211")
                    .email("rider@vaahanam.dev")
                    .displayName("Demo Rider")
                    .passwordHash(passwordEncoder.encode("password123"))
                    .build());

            // Miyapur → HITEC City corridor (Hyderabad)
            double originLat = 17.4948;
            double originLng = 78.3727;
            double destLat = 17.4434;
            double destLng = 78.3772;

            carpoolRideRepository.save(CarpoolRide.builder()
                    .host(host)
                    .origin(GeoUtils.point(originLat, originLng))
                    .destination(GeoUtils.point(destLat, destLng))
                    .routeLine(GeoUtils.line(new double[][]{
                            {originLat, originLng},
                            {destLat, destLng}
                    }))
                    .departTime(LocalTime.of(9, 0))
                    .departWindowMinutes(15)
                    .recurringDays("MON-FRI")
                    .seatsTotal(3)
                    .seatsAvailable(3)
                    .pricePerSeat(new BigDecimal("80.00"))
                    .vehicleType(VehicleType.CAR)
                    .notes("Daily office commute - AC car, no smoking")
                    .build());
        };
    }
}
