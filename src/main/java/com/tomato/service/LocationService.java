package com.tomato.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Service;

@Service
public class LocationService {

    public static class RiderLoc {
        public double lat;
        public double lng;
        public long lastSeen;
        public RiderLoc(double lat, double lng, long lastSeen) {
            this.lat = lat; this.lng = lng; this.lastSeen = lastSeen;
        }
    }

    // RiderId -> Location (in-memory GEO store - Redis GEO ki equivalent for single instance)
    public Map<String, RiderLoc> locations = new ConcurrentHashMap<>();

    // Rider pings every 5 seconds - efficient write, just map update
    public void update(String riderId, double lat, double lng) {
        locations.put(riderId, new RiderLoc(lat, lng, System.currentTimeMillis()));
    }

    // M3: Riders silent for 60 seconds go offline
    public boolean isOnline(String riderId) {
        RiderLoc l = locations.get(riderId);
        if (l == null) return false;
        return (System.currentTimeMillis() - l.lastSeen) < 60000;
    }

    // Haversine distance in KM - for nearest rider query
    public double distanceKm(double lat1, double lng1, double lat2, double lng2) {
        double R = 6371;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        return R * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    // Nearest riders within radius (KM) - for dispatch
    public List<String> nearestWithin(double lat, double lng, double radiusKm) {
        List<String> result = new ArrayList<>();
        for (Map.Entry<String, RiderLoc> e : locations.entrySet()) {
            if (!isOnline(e.getKey())) continue;
            double d = distanceKm(lat, lng, e.getValue().lat, e.getValue().lng);
            if (d <= radiusKm) result.add(e.getKey());
        }
        result.sort(Comparator.comparingDouble(rid -> {
            RiderLoc l = locations.get(rid);
            return distanceKm(lat, lng, l.lat, l.lng);
        }));
        return result;
    }
}