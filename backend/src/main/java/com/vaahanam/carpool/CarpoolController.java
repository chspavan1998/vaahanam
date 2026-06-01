package com.vaahanam.carpool;

import com.vaahanam.carpool.dto.BookRideRequest;
import com.vaahanam.carpool.dto.CarpoolBookingResponse;
import com.vaahanam.carpool.dto.CarpoolRideResponse;
import com.vaahanam.carpool.dto.HostRideRequest;
import com.vaahanam.carpool.dto.RateRideRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/carpool/rides")
@RequiredArgsConstructor
public class CarpoolController {

    private final CarpoolService carpoolService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CarpoolRideResponse host(@Valid @RequestBody HostRideRequest request) {
        return carpoolService.hostRide(request);
    }

    @GetMapping("/search")
    public List<CarpoolRideResponse> search(
            @RequestParam double fromLat,
            @RequestParam double fromLng,
            @RequestParam double toLat,
            @RequestParam double toLng
    ) {
        return carpoolService.search(fromLat, fromLng, toLat, toLng);
    }

    @PostMapping("/{id}/book")
    @ResponseStatus(HttpStatus.CREATED)
    public CarpoolBookingResponse book(
            @PathVariable UUID id,
            @Valid @RequestBody BookRideRequest request
    ) {
        return carpoolService.bookRide(id, request);
    }

    @PostMapping("/{id}/rate")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void rate(@PathVariable UUID id, @Valid @RequestBody RateRideRequest request) {
        carpoolService.rateRide(id, request);
    }
}
