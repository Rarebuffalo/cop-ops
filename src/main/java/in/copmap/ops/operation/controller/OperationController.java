package in.copmap.ops.operation.controller;

import in.copmap.ops.operation.dto.*;
import in.copmap.ops.operation.service.OperationService;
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
@RequestMapping("/api/operations")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Operations", description = "Bandobast and Nakabandi operation management")
public class OperationController {

    private final OperationService operationService;

    @PostMapping
    @PreAuthorize("hasRole('SHO') or hasRole('ADMIN')")
    @Operation(summary = "Create a new Bandobast or Nakabandi operation")
    public ResponseEntity<OperationResponse> create(
            @Valid @RequestBody CreateOperationRequest req,
            @AuthenticationPrincipal User currentUser) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(operationService.create(req, currentUser));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('OFFICER','SHO','SUPERVISOR','ADMIN')")
    @Operation(summary = "List operations (filter by type: BANDOBAST|NAKABANDI, status: PLANNED|ACTIVE|COMPLETED|CANCELLED)")
    public ResponseEntity<List<OperationResponse>> list(
            @RequestParam UUID stationId,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String status) {
        return ResponseEntity.ok(operationService.listByStation(stationId, type, status));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('OFFICER','SHO','SUPERVISOR','ADMIN')")
    @Operation(summary = "Get full operation detail with pickets and officer assignments")
    public ResponseEntity<OperationResponse> getById(@PathVariable UUID id) {
        return ResponseEntity.ok(operationService.getById(id));
    }

    @PostMapping("/{id}/pickets")
    @PreAuthorize("hasRole('SHO') or hasRole('ADMIN')")
    @Operation(summary = "Add a picket (post) to an operation")
    public ResponseEntity<OperationResponse> addPicket(
            @PathVariable UUID id,
            @Valid @RequestBody CreateOperationRequest.PicketRequest req,
            @AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(operationService.addPicket(id, req, currentUser));
    }

    @PostMapping("/{id}/assign")
    @PreAuthorize("hasRole('SHO') or hasRole('ADMIN')")
    @Operation(summary = "Assign officers to specific pickets within this operation")
    public ResponseEntity<OperationResponse> assignOfficers(
            @PathVariable UUID id,
            @Valid @RequestBody AssignToPicketRequest req,
            @AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(operationService.assignOfficers(id, req, currentUser));
    }

    @PostMapping("/{id}/activate")
    @PreAuthorize("hasRole('SHO') or hasRole('ADMIN')")
    @Operation(summary = "Activate a planned operation")
    public ResponseEntity<OperationResponse> activate(
            @PathVariable UUID id,
            @AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(operationService.activate(id, currentUser));
    }

    @PostMapping("/{id}/close")
    @PreAuthorize("hasRole('SHO') or hasRole('ADMIN')")
    @Operation(summary = "Close an active operation and generate audit summary")
    public ResponseEntity<OperationResponse> close(
            @PathVariable UUID id,
            @AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(operationService.close(id, currentUser));
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasRole('SHO') or hasRole('ADMIN')")
    @Operation(summary = "Cancel a planned operation")
    public ResponseEntity<OperationResponse> cancel(
            @PathVariable UUID id,
            @AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(operationService.cancel(id, currentUser));
    }
}
