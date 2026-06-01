package com.vaahanam.journey;

import com.vaahanam.journey.dto.AutomationManifestResponse;
import com.vaahanam.journey.dto.ClientLegQuoteRequest;
import com.vaahanam.journey.dto.SessionJourneyResponse;
import com.vaahanam.journey.dto.StartSessionJourneyRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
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

@Tag(name = "journey-automation", description = "Ride+metro+ride session automation (Rapido in WebView, no stored tokens)")
@RestController
@RequestMapping("/api/v1/journeys")
@RequiredArgsConstructor
public class JourneyAutomationController {

    private final JourneyAutomationService journeyAutomationService;

    @PostMapping("/session/start")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Plan ride+metro+ride and open client session (primary booking flow)")
    public SessionJourneyResponse startSession(@Valid @RequestBody StartSessionJourneyRequest request) {
        return journeyAutomationService.startSessionJourney(request);
    }

    @GetMapping("/{id}/automation")
    @Operation(summary = "Current automation step for WebView executor")
    public AutomationManifestResponse automation(@PathVariable UUID id) {
        return journeyAutomationService.manifest(id);
    }

    @PostMapping("/{id}/rapido-session-ready")
    @Operation(summary = "Client reports Rapido login complete in WebView")
    public AutomationManifestResponse rapidoSessionReady(@PathVariable UUID id) {
        return journeyAutomationService.markRapidoSessionReady(id);
    }

    @PostMapping("/legs/{legId}/client-quote")
    @Operation(summary = "WebView posts live Rapido fare for active leg")
    public AutomationManifestResponse clientQuote(
            @PathVariable UUID legId,
            @Valid @RequestBody ClientLegQuoteRequest request
    ) {
        return journeyAutomationService.submitClientQuote(legId, request);
    }

    @PostMapping("/legs/{legId}/handoff")
    @Operation(summary = "Prepare deep link before opening Rapido book UI")
    public AutomationManifestResponse handoff(@PathVariable UUID legId) {
        return journeyAutomationService.markLegHandedOff(legId);
    }

    @PostMapping("/legs/{legId}/complete")
    @Operation(summary = "User finished leg in Rapido/metro — advance journey")
    public AutomationManifestResponse completeLeg(@PathVariable UUID legId) {
        return journeyAutomationService.completeLeg(legId);
    }
}
