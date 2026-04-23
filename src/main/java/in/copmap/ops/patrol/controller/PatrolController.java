package in.copmap.ops.patrol.controller;

import in.copmap.ops.patrol.domain.PatrolStatus;
import in.copmap.ops.patrol.dto.AssignOfficersRequest;
import in.copmap.ops.patrol.dto.CreatePatrolRequest;
import in.copmap.ops.patrol.dto.PatrolResponse;
import in.copmap.ops.patrol.service.PatrolService;
import in.copmap.ops.user.domain.User;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/patrols")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Patrols", description = "Plan, assign, activate, and close patrol operations")
public class PatrolController {

    private final PatrolService patrolService;

    @PostMapping
    @PreAuthorize("hasRole('SHO') or hasRole('ADMIN')")
    @Operation(summary = "Create a new patrol plan with optional waypoints")
    public ResponseEntity<PatrolResponse> create(
            @Valid @RequestBody CreatePatrolRequest req,
            @AuthenticationPrincipal User currentUser) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(patrolService.create(req, currentUser));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('OFFICER','SHO','SUPERVISOR','ADMIN')")
    @Operation(summary = "List patrols for a station (optionally filtered by status)")
    public ResponseEntity<List<PatrolResponse>> list(
            @RequestParam UUID stationId,
            @RequestParam(required = false) PatrolStatus status) {
        return ResponseEntity.ok(patrolService.listByStation(stationId, status));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('OFFICER','SHO','SUPERVISOR','ADMIN')")
    @Operation(summary = "Get full patrol detail including waypoints and assignments")
    public ResponseEntity<PatrolResponse> getById(@PathVariable UUID id) {
        return ResponseEntity.ok(patrolService.getById(id));
    }

    @PostMapping("/{id}/assign")
    @PreAuthorize("hasRole('SHO') or hasRole('ADMIN')")
    @Operation(summary = "Assign officers to a patrol with optional shift times")
    public ResponseEntity<PatrolResponse> assignOfficers(
            @PathVariable UUID id,
            @Valid @RequestBody AssignOfficersRequest req,
            @AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(patrolService.assignOfficers(id, req, currentUser));
    }

    @PostMapping("/{id}/activate")
    @PreAuthorize("hasRole('SHO') or hasRole('ADMIN')")
    @Operation(summary = "Transition patrol from PLANNED → ACTIVE")
    public ResponseEntity<PatrolResponse> activate(
            @PathVariable UUID id,
            @AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(patrolService.activate(id, currentUser));
    }

    @PostMapping("/{id}/close")
    @PreAuthorize("hasRole('SHO') or hasRole('ADMIN')")
    @Operation(summary = "Close an active patrol — marks unattended officers as ABSENT")
    public ResponseEntity<PatrolResponse> close(
            @PathVariable UUID id,
            @AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(patrolService.close(id, currentUser));
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasRole('SHO') or hasRole('ADMIN')")
    @Operation(summary = "Cancel a planned patrol")
    public ResponseEntity<PatrolResponse> cancel(
            @PathVariable UUID id,
            @AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(patrolService.cancel(id, currentUser));
    }
}
