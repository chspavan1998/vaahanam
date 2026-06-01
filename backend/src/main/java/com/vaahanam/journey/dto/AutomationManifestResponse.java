package com.vaahanam.journey.dto;

import com.vaahanam.platform.enums.AutomationAction;
import com.vaahanam.platform.enums.LegMode;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record AutomationManifestResponse(
        UUID journeyId,
        String planType,
        boolean rapidoSessionReady,
        boolean firstRideBooked,
        AutomationAction currentAction,
        ActiveLegStep activeLeg,
        String sessionPageUrl,
        String rapidoHomeUrl,
        List<LegSummary> legs
) {

    public record ActiveLegStep(
            UUID legId,
            int seq,
            LegMode mode,
            String providerCode,
            double fromLat,
            double fromLng,
            double toLat,
            double toLng,
            String pickupLabel,
            String dropLabel,
            boolean automationEligible,
            String handoffUrl
    ) {
    }

    public record LegSummary(
            UUID legId,
            int seq,
            LegMode mode,
            String providerCode,
            String legState,
            BigDecimal fare,
            boolean fareExact,
            boolean automationEligible
    ) {
    }
}
