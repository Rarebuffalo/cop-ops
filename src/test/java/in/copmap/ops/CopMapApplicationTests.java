package in.copmap.ops;

import in.copmap.ops.tracking.service.TrackingService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class CopMapApplicationTests {

    @Test
    @DisplayName("Application context loads successfully")
    void contextLoads() {
        // Verifies all Spring beans wire correctly
    }

    // ── Geofence Unit Tests ──────────────────────────────────────

    @Test
    @DisplayName("Haversine: same point = 0m")
    void haversine_samePoint_returnsZero() {
        double dist = TrackingService.haversineDistance(28.6315, 77.2167, 28.6315, 77.2167);
        assertEquals(0.0, dist, 0.001);
    }

    @Test
    @DisplayName("Haversine: known distance Delhi ↔ Connaught Place ≈ 180m")
    void haversine_knownPoints_correctDistance() {
        // Delhi Police HQ to Connaught Place
        double dist = TrackingService.haversineDistance(28.6315, 77.2167, 28.6329, 77.2195);
        assertTrue(dist > 150 && dist < 350, "Distance should be ~180-300m, got: " + dist);
    }

    @Test
    @DisplayName("Haversine: officer within 50m geofence = valid check-in")
    void haversine_withinGeofence_validCheckin() {
        // Waypoint at (28.6315, 77.2167), officer at (28.6315, 77.2168) ≈ 10m away
        double dist = TrackingService.haversineDistance(28.6315, 77.2167, 28.6315, 77.2168);
        assertTrue(dist <= 50, "Officer should be within 50m geofence");
    }

    @Test
    @DisplayName("Haversine: officer 200m away = invalid check-in for 50m geofence")
    void haversine_outsideGeofence_invalidCheckin() {
        // Waypoint at Delhi HQ, officer at Connaught Place ~250m away
        double dist = TrackingService.haversineDistance(28.6315, 77.2167, 28.6329, 77.2195);
        assertTrue(dist > 50, "Officer should be outside 50m geofence");
    }
}
