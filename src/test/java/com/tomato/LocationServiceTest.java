package com.tomato;
import com.tomato.service.LocationService;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class LocationServiceTest {
    LocationService loc = new LocationService();
    @Test void samePointDistanceZero() {
        assertEquals(0.0, loc.distanceKm(17.386, 78.487, 17.386, 78.487), 0.001);
    }
    @Test void nearbyDistanceReasonable() {
        double d = loc.distanceKm(17.386, 78.487, 17.395, 78.4967);
        assertTrue(d > 1.0 && d < 2.0);
    }
    @Test void nearestFindsOnlineRider() {
        loc.update("RIDER-9", 17.386, 78.487);
        assertTrue(loc.nearestWithin(17.385, 78.4867, 5).contains("RIDER-9"));
        assertTrue(loc.isOnline("RIDER-9"));
    }
}
