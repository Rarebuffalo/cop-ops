package in.copmap.ops.tracking.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import in.copmap.ops.assignment.domain.Assignment;
import in.copmap.ops.assignment.domain.AssignmentStatus;
import in.copmap.ops.assignment.repository.AssignmentRepository;
import in.copmap.ops.patrol.domain.PatrolWaypoint;
import in.copmap.ops.patrol.repository.PatrolWaypointRepository;
import in.copmap.ops.tracking.domain.PatrolLog;
import in.copmap.ops.tracking.dto.LocationPingRequest;
import in.copmap.ops.tracking.dto.OfficerLocation;
import in.copmap.ops.tracking.dto.WaypointCheckinRequest;
import in.copmap.ops.tracking.repository.PatrolLogRepository;
import in.copmap.ops.user.domain.User;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.UUID;

/**
 * Tracking Service — handles:
 *  1. Location pings (officer → server every 30s)
 *  2. Waypoint check-ins (officer at a beat stop)
 *  3. Assignment check-in / check-out
 *
 * Redis key: location:{officerId}  →  OfficerLocation JSON  (TTL 90s)
 * If TTL expires, officer is considered "out of contact".
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TrackingService {

    private static final String LOCATION_KEY_PREFIX = "location:";
    private static final Duration LOCATION_TTL       = Duration.ofSeconds(90);
    private static final double EARTH_RADIUS_M       = 6_371_000.0;

    private final RedisTemplate<String, Object> redisTemplate;
    private final AssignmentRepository          assignmentRepository;
    private final PatrolWaypointRepository      waypointRepository;
    private final PatrolLogRepository           patrolLogRepository;
    private final JdbcTemplate                  jdbcTemplate;
    private final ObjectMapper                  objectMapper;

    // ── 1. Location Ping ─────────────────────────────────────────

    @Transactional
    public void recordPing(LocationPingRequest req, User officer) {
        // Persist to partitioned Postgres table via JdbcTemplate (bypasses Hibernate
        // limitation with composite-PK partitioned tables)
        jdbcTemplate.update(
            """
            INSERT INTO location_pings (officer_id, lat, lng, accuracy_m, pinged_at, operation_id, patrol_id)
            VALUES (?, ?, ?, ?, NOW(), ?, ?)
            """,
            officer.getId(), req.getLat(), req.getLng(), req.getAccuracyM(),
            req.getOperationId(), req.getPatrolId()
        );

        // Update Redis cache — live map reads this
        String activeAssignmentStatus = resolveOfficerDutyStatus(officer.getId());
        OfficerLocation loc = OfficerLocation.builder()
                .officerId(officer.getId())
                .officerName(officer.getFullName())
                .badgeNo(officer.getBadgeNo())
                .lat(req.getLat())
                .lng(req.getLng())
                .lastPing(Instant.now())
                .dutyStatus(activeAssignmentStatus)
                .operationId(req.getOperationId())
                .patrolId(req.getPatrolId())
                .build();

        redisTemplate.opsForValue().set(
            LOCATION_KEY_PREFIX + officer.getId(),
            loc,
            LOCATION_TTL
        );

        log.debug("Ping recorded: officer={} lat={} lng={}", officer.getBadgeNo(), req.getLat(), req.getLng());
    }

    // ── 2. Waypoint Check-In ─────────────────────────────────────

    @Transactional
    public Map<String, Object> waypointCheckin(WaypointCheckinRequest req, User officer) {
        PatrolWaypoint waypoint = waypointRepository.findById(req.getWaypointId())
                .orElseThrow(() -> new NoSuchElementException("Waypoint not found"));

        Assignment assignment = assignmentRepository
                .findByOfficer_IdAndPatrol_Id(officer.getId(), waypoint.getPatrol().getId())
                .orElseThrow(() -> new IllegalStateException(
                    "You are not assigned to this patrol"));

        // Geofence validation
        double distanceM = haversineDistance(
            req.getLat().doubleValue(), req.getLng().doubleValue(),
            waypoint.getLat().doubleValue(), waypoint.getLng().doubleValue()
        );
        boolean isValid = distanceM <= waypoint.getRadiusM();

        PatrolLog pl = PatrolLog.builder()
                .patrol(waypoint.getPatrol())
                .assignment(assignment)
                .waypoint(waypoint)
                .lat(req.getLat())
                .lng(req.getLng())
                .valid(isValid)
                .notes(req.getNotes())
                .build();
        patrolLogRepository.save(pl);

        if (!isValid) {
            log.warn("Officer {} checked in at waypoint {} but was {:.1f}m outside geofence (radius={}m)",
                    officer.getBadgeNo(), waypoint.getName(), distanceM - waypoint.getRadiusM(), waypoint.getRadiusM());
        }

        return Map.of(
            "waypointId", waypoint.getId(),
            "waypointName", waypoint.getName(),
            "distanceM", Math.round(distanceM),
            "isValid", isValid,
            "message", isValid ? "Check-in valid ✓" : "Check-in recorded but outside geofence ⚠"
        );
    }

    // ── 3. Assignment Check-in / Check-out ───────────────────────

    @Transactional
    public Assignment checkIn(UUID assignmentId, User officer) {
        Assignment a = assignmentRepository.findById(assignmentId)
                .orElseThrow(() -> new NoSuchElementException("Assignment not found"));

        if (!a.getOfficer().getId().equals(officer.getId())) {
            throw new IllegalStateException("You cannot check in for another officer's assignment");
        }
        if (a.getStatus() != AssignmentStatus.ASSIGNED) {
            throw new IllegalStateException("Assignment is already in status: " + a.getStatus());
        }

        a.setStatus(AssignmentStatus.ON_DUTY);
        a.setCheckedInAt(Instant.now());
        return assignmentRepository.save(a);
    }

    @Transactional
    public Assignment checkOut(UUID assignmentId, User officer) {
        Assignment a = assignmentRepository.findById(assignmentId)
                .orElseThrow(() -> new NoSuchElementException("Assignment not found"));

        if (!a.getOfficer().getId().equals(officer.getId())) {
            throw new IllegalStateException("You cannot check out for another officer's assignment");
        }
        if (a.getStatus() != AssignmentStatus.ON_DUTY) {
            throw new IllegalStateException("Cannot check out from status: " + a.getStatus());
        }

        a.setStatus(AssignmentStatus.COMPLETED);
        a.setCheckedOutAt(Instant.now());
        return assignmentRepository.save(a);
    }

    // ── Private Helpers ──────────────────────────────────────────

    private String resolveOfficerDutyStatus(UUID officerId) {
        return assignmentRepository.findByOfficer_IdAndStatus(officerId, AssignmentStatus.ON_DUTY)
                .map(a -> "ON_DUTY")
                .orElse("ASSIGNED");
    }

    /**
     * Haversine formula — great-circle distance between two GPS coordinates.
     * Returns distance in metres.
     */
    public static double haversineDistance(double lat1, double lng1, double lat2, double lng2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                 + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                 * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        return EARTH_RADIUS_M * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }
}
