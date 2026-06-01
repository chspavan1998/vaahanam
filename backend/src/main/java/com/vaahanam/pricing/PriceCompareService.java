package com.vaahanam.pricing;

import com.vaahanam.platform.routing.OsrmClient;
import com.vaahanam.providers.core.FareEstimate;
import com.vaahanam.providers.core.GeoPoint;
import com.vaahanam.providers.core.RideProviderAdapter;
import com.vaahanam.providers.core.RideRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Service
@RequiredArgsConstructor
public class PriceCompareService {

    private final List<RideProviderAdapter> adapters;
    private final OsrmClient osrmClient;
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

    @Cacheable(cacheNames = "fareEstimates", key = "#from.lat() + ':' + #from.lng() + ':' + #to.lat() + ':' + #to.lng() + ':' + #vehicleClass")
    public List<FareEstimate> compare(GeoPoint from, GeoPoint to, String vehicleClass) {
        var route = osrmClient.route(from, to);
        return compareSegment(new RideRequest(from, to, vehicleClass, route));
    }

    public List<FareEstimate> compareSegment(RideRequest request) {
        SecurityContext securityContext = SecurityContextHolder.getContext();
        List<CompletableFuture<FareEstimate>> futures = adapters.stream()
                .filter(adapter -> adapter.supports(request.from(), request.to()))
                .map(adapter -> CompletableFuture.supplyAsync(() -> {
                    SecurityContextHolder.setContext(securityContext);
                    try {
                        return adapter.estimate(request);
                    } finally {
                        SecurityContextHolder.clearContext();
                    }
                }, executor))
                .toList();

        return futures.stream()
                .map(CompletableFuture::join)
                .sorted(Comparator.comparing(FareEstimate::lowFare))
                .toList();
    }
}
