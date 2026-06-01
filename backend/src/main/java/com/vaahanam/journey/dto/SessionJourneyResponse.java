package com.vaahanam.journey.dto;

import java.util.UUID;

public record SessionJourneyResponse(
        UUID journeyId,
        String sessionUrl,
        AutomationManifestResponse manifest
) {
}
