package in.copmap.ops.operation.service;

import in.copmap.ops.assignment.domain.Assignment;
import in.copmap.ops.assignment.domain.AssignmentStatus;
import in.copmap.ops.assignment.repository.AssignmentRepository;
import in.copmap.ops.audit.service.AuditService;
import in.copmap.ops.operation.domain.*;
import in.copmap.ops.operation.dto.*;
import in.copmap.ops.operation.repository.OperationRepository;
import in.copmap.ops.operation.repository.PicketRepository;
import in.copmap.ops.user.domain.User;
import in.copmap.ops.user.repository.StationRepository;
import in.copmap.ops.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class OperationService {

    private final OperationRepository  operationRepository;
    private final PicketRepository     picketRepository;
    private final AssignmentRepository assignmentRepository;
    private final UserRepository       userRepository;
    private final StationRepository    stationRepository;
    private final AuditService         auditService;

    // ── Create ─────────────────────────────────────────────────

    public OperationResponse create(CreateOperationRequest req, User planner) {
        if (req.getEndTime().isBefore(req.getStartTime())) {
            throw new IllegalArgumentException("End time must be after start time");
        }

        OperationType type;
        try {
            type = OperationType.valueOf(req.getType().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid operation type. Use BANDOBAST or NAKABANDI");
        }

        var station = stationRepository.findById(req.getStationId())
                .orElseThrow(() -> new NoSuchElementException("Station not found"));

        Operation op = Operation.builder()
                .type(type)
                .title(req.getTitle())
                .description(req.getDescription())
                .locationName(req.getLocationName())
                .lat(req.getLat())
                .lng(req.getLng())
                .station(station)
                .plannedBy(planner)
                .startTime(req.getStartTime())
                .endTime(req.getEndTime())
                .build();

        if (req.getPickets() != null) {
            req.getPickets().forEach(pr -> op.getPickets().add(
                Picket.builder()
                    .operation(op)
                    .name(pr.getName())
                    .lat(pr.getLat())
                    .lng(pr.getLng())
                    .capacity(pr.getCapacity())
                    .build()
            ));
        }

        Operation saved = operationRepository.save(op);
        auditService.record("OPERATION", saved.getId(), "CREATED",
                planner.getId(), null,
                Map.of("type", saved.getType().name(), "title", saved.getTitle()));

        log.info("Operation {} ({}) created by {}", saved.getId(), type, planner.getBadgeNo());
        return toResponse(saved);
    }

    // ── Read ───────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<OperationResponse> listByStation(UUID stationId, String type, String status) {
        OperationType opType = type != null ? OperationType.valueOf(type.toUpperCase()) : null;
        OperationStatus opStatus = status != null ? OperationStatus.valueOf(status.toUpperCase()) : null;

        List<Operation> ops;
        if (opType != null && opStatus != null) {
            ops = operationRepository.findByStation_IdAndTypeAndStatusOrderByStartTimeDesc(stationId, opType, opStatus);
        } else if (opType != null) {
            ops = operationRepository.findByStation_IdAndTypeOrderByStartTimeDesc(stationId, opType);
        } else if (opStatus != null) {
            ops = operationRepository.findByStation_IdAndStatusOrderByStartTimeDesc(stationId, opStatus);
        } else {
            ops = operationRepository.findByStation_IdOrderByStartTimeDesc(stationId);
        }

        return ops.stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public OperationResponse getById(UUID id) {
        return toResponse(findOrThrow(id));
    }

    // ── Picket Management ──────────────────────────────────────

    public OperationResponse addPicket(UUID operationId, CreateOperationRequest.PicketRequest req, User actor) {
        Operation op = findOrThrow(operationId);
        if (op.getStatus() == OperationStatus.COMPLETED || op.getStatus() == OperationStatus.CANCELLED) {
            throw new IllegalStateException("Cannot add picket to a " + op.getStatus() + " operation");
        }

        Picket picket = Picket.builder()
                .operation(op)
                .name(req.getName())
                .lat(req.getLat())
                .lng(req.getLng())
                .capacity(req.getCapacity())
                .build();
        picketRepository.save(picket);

        auditService.record("OPERATION", operationId, "PICKET_ADDED", actor.getId(),
                null, Map.of("picketName", req.getName()));

        return toResponse(operationRepository.findById(operationId).orElseThrow());
    }

    // ── Assign Officers to Pickets ─────────────────────────────

    public OperationResponse assignOfficers(UUID operationId, AssignToPicketRequest req, User actor) {
        Operation op = findOrThrow(operationId);
        if (op.getStatus() == OperationStatus.COMPLETED || op.getStatus() == OperationStatus.CANCELLED) {
            throw new IllegalStateException("Cannot assign officers to a " + op.getStatus() + " operation");
        }

        int assigned = 0;
        for (var ar : req.getAssignments()) {
            User officer = userRepository.findById(ar.getOfficerId())
                    .orElseThrow(() -> new NoSuchElementException("Officer not found: " + ar.getOfficerId()));
            Picket picket = picketRepository.findById(ar.getPicketId())
                    .orElseThrow(() -> new NoSuchElementException("Picket not found: " + ar.getPicketId()));

            if (!picket.getOperation().getId().equals(operationId)) {
                throw new IllegalArgumentException("Picket does not belong to this operation");
            }

            Assignment a = Assignment.builder()
                    .officer(officer)
                    .picket(picket)
                    .shiftStart(ar.getShiftStart())
                    .shiftEnd(ar.getShiftEnd())
                    .build();
            assignmentRepository.save(a);
            assigned++;
        }

        auditService.record("OPERATION", operationId, "OFFICERS_ASSIGNED", actor.getId(),
                null, Map.of("count", assigned));

        return toResponse(operationRepository.findById(operationId).orElseThrow());
    }

    // ── Status Transitions ─────────────────────────────────────

    public OperationResponse activate(UUID id, User actor) {
        Operation op = findOrThrow(id);
        if (op.getStatus() != OperationStatus.PLANNED) {
            throw new IllegalStateException("Only PLANNED operations can be activated");
        }
        op.setStatus(OperationStatus.ACTIVE);
        operationRepository.save(op);
        auditService.record("OPERATION", id, "ACTIVATED", actor.getId(),
                Map.of("status", "PLANNED"), Map.of("status", "ACTIVE"));
        return toResponse(op);
    }

    public OperationResponse close(UUID id, User actor) {
        Operation op = findOrThrow(id);
        if (op.getStatus() != OperationStatus.ACTIVE) {
            throw new IllegalStateException("Only ACTIVE operations can be closed");
        }

        // Mark unattended officers as ABSENT
        op.getPickets().forEach(picket ->
            assignmentRepository.findByPicket_Id(picket.getId()).stream()
                .filter(a -> a.getStatus() == AssignmentStatus.ASSIGNED)
                .forEach(a -> {
                    a.setStatus(AssignmentStatus.ABSENT);
                    assignmentRepository.save(a);
                })
        );

        op.setStatus(OperationStatus.COMPLETED);
        operationRepository.save(op);
        auditService.record("OPERATION", id, "CLOSED", actor.getId(),
                Map.of("status", "ACTIVE"), Map.of("status", "COMPLETED"));
        return toResponse(op);
    }

    public OperationResponse cancel(UUID id, User actor) {
        Operation op = findOrThrow(id);
        if (op.getStatus() != OperationStatus.PLANNED) {
            throw new IllegalStateException("Only PLANNED operations can be cancelled");
        }
        op.setStatus(OperationStatus.CANCELLED);
        operationRepository.save(op);
        auditService.record("OPERATION", id, "CANCELLED", actor.getId(),
                Map.of("status", "PLANNED"), Map.of("status", "CANCELLED"));
        return toResponse(op);
    }

    // ── Private Helpers ────────────────────────────────────────

    private Operation findOrThrow(UUID id) {
        return operationRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Operation not found: " + id));
    }

    OperationResponse toResponse(Operation op) {
        List<OperationResponse.PicketResponse> picketResponses = op.getPickets().stream()
                .map(p -> {
                    List<Assignment> picketAssignments = assignmentRepository.findByPicket_Id(p.getId());
                    List<OperationResponse.AssignedOfficer> officers = picketAssignments.stream()
                            .map(a -> OperationResponse.AssignedOfficer.builder()
                                    .assignmentId(a.getId())
                                    .officerId(a.getOfficer().getId())
                                    .officerName(a.getOfficer().getFullName())
                                    .badgeNo(a.getOfficer().getBadgeNo())
                                    .status(a.getStatus().name())
                                    .checkedInAt(a.getCheckedInAt())
                                    .build())
                            .toList();

                    return OperationResponse.PicketResponse.builder()
                            .id(p.getId())
                            .name(p.getName())
                            .lat(p.getLat())
                            .lng(p.getLng())
                            .capacity(p.getCapacity())
                            .assignedOfficers(officers)
                            .build();
                })
                .toList();

        return OperationResponse.builder()
                .id(op.getId())
                .type(op.getType().name())
                .title(op.getTitle())
                .description(op.getDescription())
                .locationName(op.getLocationName())
                .lat(op.getLat())
                .lng(op.getLng())
                .stationId(op.getStation().getId())
                .stationName(op.getStation().getName())
                .plannedBy(op.getPlannedBy().getFullName())
                .startTime(op.getStartTime())
                .endTime(op.getEndTime())
                .status(op.getStatus().name())
                .createdAt(op.getCreatedAt())
                .pickets(picketResponses)
                .build();
    }
}
