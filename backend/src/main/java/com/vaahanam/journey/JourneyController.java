package com.vaahanam.journey;

import com.vaahanam.journey.dto.CreateJourneyRequest;
import com.vaahanam.journey.dto.JourneyPlanResponse;
import com.vaahanam.journey.dto.JourneyResponse;
import com.vaahanam.journey.dto.JourneySuggestResponse;
import com.vaahanam.journey.dto.PlanJourneyRequest;
import com.vaahanam.providers.core.BookingHandoff;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/journeys")
@RequiredArgsConstructor
public class JourneyController {

    private final JourneyService journeyService;

    @PostMapping("/suggest")
    public JourneySuggestResponse suggest(@Valid @RequestBody PlanJourneyRequest request) {
        return journeyService.suggest(request);
    }

    @PostMapping("/plan")
    public JourneyPlanResponse plan(@Valid @RequestBody PlanJourneyRequest request) {
        return journeyService.plan(request);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public JourneyResponse create(@Valid @RequestBody CreateJourneyRequest request) {
        return journeyService.create(request);
    }

    @PostMapping("/{id}/start")
    public JourneyResponse start(@PathVariable UUID id) {
        return journeyService.start(id);
    }

    @GetMapping("/{id}")
    public JourneyResponse get(@PathVariable UUID id) {
        return journeyService.get(id);
    }

    @PostMapping("/{id}/advance")
    public JourneyResponse advance(@PathVariable UUID id) {
        return journeyService.advance(id);
    }

    @PostMapping("/{id}/cancel")
    public JourneyResponse cancel(@PathVariable UUID id) {
        return journeyService.cancel(id);
    }
}
