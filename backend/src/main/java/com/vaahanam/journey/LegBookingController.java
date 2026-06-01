package com.vaahanam.journey;

import com.vaahanam.providers.core.BookingHandoff;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/legs")
@RequiredArgsConstructor
public class LegBookingController {

    private final JourneyService journeyService;

    @PostMapping("/{id}/book")
    public BookingHandoff book(@PathVariable UUID id) {
        return journeyService.bookLeg(id);
    }
}
