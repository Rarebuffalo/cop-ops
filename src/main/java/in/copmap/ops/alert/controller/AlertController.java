package in.copmap.ops.alert.controller;

import in.copmap.ops.alert.dto.AlertResponse;
import in.copmap.ops.alert.dto.RaiseAlertRequest;
import in.copmap.ops.alert.service.AlertService;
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
@RequestMapping("/api/alerts")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Alerts", description = "Raise, acknowledge, and resolve operational alerts")
public class AlertController {

    private final AlertService alertService;

    @PostMapping
    @PreAuthorize("hasAnyRole('OFFICER','SHO','SUPERVISOR','ADMIN')")
    @Operation(summary = "Raise a new alert (SOS, suspicious activity, crowd surge, etc.)")
    public ResponseEntity<AlertResponse> raise(
            @Valid @RequestBody RaiseAlertRequest req,
            @AuthenticationPrincipal User currentUser) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(alertService.raise(req, currentUser));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('SHO','SUPERVISOR','ADMIN')")
    @Operation(summary = "List alerts for a station (filter by status: OPEN|ACKNOWLEDGED|RESOLVED)")
    public ResponseEntity<List<AlertResponse>> list(
            @RequestParam UUID stationId,
            @RequestParam(required = false) String status) {
        return ResponseEntity.ok(alertService.listByStation(stationId, status));
    }

    @PutMapping("/{id}/acknowledge")
    @PreAuthorize("hasAnyRole('SHO','SUPERVISOR','ADMIN')")
    @Operation(summary = "Acknowledge an open alert")
    public ResponseEntity<AlertResponse> acknowledge(
            @PathVariable UUID id,
            @AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(alertService.acknowledge(id, currentUser));
    }

    @PutMapping("/{id}/resolve")
    @PreAuthorize("hasAnyRole('SHO','SUPERVISOR','ADMIN')")
    @Operation(summary = "Mark an alert as resolved")
    public ResponseEntity<AlertResponse> resolve(
            @PathVariable UUID id,
            @AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(alertService.resolve(id, currentUser));
    }
}
