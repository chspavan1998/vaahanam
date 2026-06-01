package com.vaahanam.journey;

import com.vaahanam.platform.geo.GeoUtils;
import com.vaahanam.providers.core.GeoPoint;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;

@Component
public class MetroRoutingService {

    private static final List<MetroStation> STATIONS = List.of(
            new MetroStation("Miyapur", 17.4948, 78.3727),
            new MetroStation("JNTU College", 17.4986, 78.3914),
            new MetroStation("KPHB Colony", 17.4938, 78.4012),
            new MetroStation("Kukatpally", 17.4848, 78.4138),
            new MetroStation("Moosapet", 17.4794, 78.4221),
            new MetroStation("Bharat Nagar", 17.4721, 78.4278),
            new MetroStation("Erragadda", 17.4554, 78.4338),
            new MetroStation("Ameerpet", 17.4354, 78.4482),
            new MetroStation("Panjagutta", 17.4289, 78.4489),
            new MetroStation("Irrum Manzil", 17.4204, 78.4550),
            new MetroStation("Khairatabad", 17.4124, 78.4608),
            new MetroStation("Raidurg", 17.4422, 78.3908),
            new MetroStation("HITEC City", 17.4434, 78.3772)
    );

    public record MetroRoute(MetroStation entry, MetroStation exit, double totalDirectKm) {
    }

    public MetroRoute planRoute(GeoPoint origin, GeoPoint destination) {
        MetroStation entry = nearestStation(origin);
        MetroStation exit = nearestStation(destination);

        if (entry.name().equals(exit.name())) {
            final MetroStation entryRef = entry;
            exit = STATIONS.stream()
                    .filter(station -> !station.name().equals(entryRef.name()))
                    .min(Comparator.comparingDouble(station ->
                            GeoUtils.haversineKm(station.lat(), station.lng(), destination.lat(), destination.lng())))
                    .orElse(exit);
        }

        int entryIdx = STATIONS.indexOf(entry);
        int exitIdx = STATIONS.indexOf(exit);
        if (entryIdx >= 0 && exitIdx >= 0 && entryIdx > exitIdx) {
            MetroStation tmp = entry;
            entry = exit;
            exit = tmp;
        }

        double directKm = GeoUtils.haversineKm(origin.lat(), origin.lng(), destination.lat(), destination.lng());
        return new MetroRoute(entry, exit, directKm);
    }

    public boolean shouldUseMetro(GeoPoint origin, GeoPoint destination) {
        double directKm = GeoUtils.haversineKm(origin.lat(), origin.lng(), destination.lat(), destination.lng());
        return directKm >= 5.0 && isInHyderabad(origin) && isInHyderabad(destination);
    }

    private MetroStation nearestStation(GeoPoint point) {
        return STATIONS.stream()
                .min(Comparator.comparingDouble(station ->
                        GeoUtils.haversineKm(station.lat(), station.lng(), point.lat(), point.lng())))
                .orElse(STATIONS.getFirst());
    }

    private boolean isInHyderabad(GeoPoint point) {
        return point.lat() >= 17.2 && point.lat() <= 17.6
                && point.lng() >= 78.2 && point.lng() <= 78.6;
    }
}
