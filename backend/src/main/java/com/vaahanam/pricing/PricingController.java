package com.vaahanam.pricing;

import com.vaahanam.pricing.dto.CompareRequest;
import com.vaahanam.providers.core.FareEstimate;
import com.vaahanam.providers.core.GeoPoint;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/pricing")
@RequiredArgsConstructor
public class PricingController {

    private final PriceCompareService priceCompareService;

    @PostMapping("/compare")
    public List<FareEstimate> compare(@Valid @RequestBody CompareRequest request) {
        GeoPoint from = new GeoPoint(request.fromLat(), request.fromLng());
        GeoPoint to = new GeoPoint(request.toLat(), request.toLng());
        return priceCompareService.compare(from, to, request.vehicleClass());
    }
}
