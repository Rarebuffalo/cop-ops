package in.copmap.ops.tracking.controller;

import in.copmap.ops.assignment.domain.Assignment;
import in.copmap.ops.tracking.dto.LocationPingRequest;
import in.copmap.ops.tracking.dto.WaypointCheckinRequest;
import in.copmap.ops.tracking.service.TrackingService;
import in.copmap.ops.user.domain.User;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/tracking")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Tracking", description = "Officer location pings and duty check-in/check-out")
public class TrackingController {

    private final TrackingService trackingService;

    /**
     * Called by officer app every ~30 seconds.
     * Saves to DB + updates Redis location cache.
     */
    @PostMapping("/ping")
    @PreAuthorize("hasRole('OFFICER') or hasRole('SHO')")
    @Operation(summary = "Officer sends current GPS location (call every 30s)")
    public ResponseEntity<Map<String, String>> ping(
            @Valid @RequestBody LocationPingRequest req,
            @AuthenticationPrincipal User currentUser) {
        trackingService.recordPing(req, currentUser);
        return ResponseEntity.ok(Map.of("status", "ok"));
    }

    /**
     * Officer checks in at a specific waypoint during patrol.
     * GPS is validated against the waypoint's geofence radius.
     */
    @PostMapping("/waypoint-checkin")
    @PreAuthorize("hasRole('OFFICER') or hasRole('SHO')")
    @Operation(summary = "Officer checks in at a patrol waypoint — GPS validated against geofence")
    public ResponseEntity<Map<String, Object>> waypointCheckin(
            @Valid @RequestBody WaypointCheckinRequest req,
            @AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(trackingService.waypointCheckin(req, currentUser));
    }

    /**
     * Officer checks in to their assigned duty (bandobast picket or patrol shift start).
     */
    @PostMapping("/checkin/{assignmentId}")
    @PreAuthorize("hasRole('OFFICER') or hasRole('SHO')")
    @Operation(summary = "Check in to assigned duty (ASSIGNED → ON_DUTY)")
    public ResponseEntity<Map<String, Object>> checkIn(
            @PathVariable UUID assignmentId,
            @AuthenticationPrincipal User currentUser) {
        Assignment a = trackingService.checkIn(assignmentId, currentUser);
        return ResponseEntity.ok(Map.of(
            "assignmentId", a.getId(),
            "status", a.getStatus().name(),
            "checkedInAt", a.getCheckedInAt().toString()
        ));
    }

    /**
     * Officer checks out at end of duty.
     */
    @PostMapping("/checkout/{assignmentId}")
    @PreAuthorize("hasRole('OFFICER') or hasRole('SHO')")
    @Operation(summary = "Check out of duty (ON_DUTY → COMPLETED)")
    public ResponseEntity<Map<String, Object>> checkOut(
            @PathVariable UUID assignmentId,
            @AuthenticationPrincipal User currentUser) {
        Assignment a = trackingService.checkOut(assignmentId, currentUser);
        return ResponseEntity.ok(Map.of(
            "assignmentId", a.getId(),
            "status", a.getStatus().name(),
            "checkedOutAt", a.getCheckedOutAt().toString()
        ));
    }
}
