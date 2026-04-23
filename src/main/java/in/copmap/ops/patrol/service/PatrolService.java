package in.copmap.ops.patrol.service;

import in.copmap.ops.assignment.domain.Assignment;
import in.copmap.ops.assignment.domain.AssignmentStatus;
import in.copmap.ops.assignment.repository.AssignmentRepository;
import in.copmap.ops.audit.service.AuditService;
import in.copmap.ops.patrol.domain.Patrol;
import in.copmap.ops.patrol.domain.PatrolStatus;
import in.copmap.ops.patrol.domain.PatrolWaypoint;
import in.copmap.ops.patrol.dto.AssignOfficersRequest;
import in.copmap.ops.patrol.dto.CreatePatrolRequest;
import in.copmap.ops.patrol.dto.PatrolResponse;
import in.copmap.ops.patrol.repository.PatrolRepository;
import in.copmap.ops.user.domain.User;
import in.copmap.ops.user.repository.StationRepository;
import in.copmap.ops.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.IntStream;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class PatrolService {

    private final PatrolRepository     patrolRepository;
    private final AssignmentRepository assignmentRepository;
    private final UserRepository       userRepository;
    private final StationRepository    stationRepository;
    private final AuditService         auditService;

    // ── Create ─────────────────────────────────────────────────

    public PatrolResponse create(CreatePatrolRequest req, User planner) {
        if (req.getEndTime().isBefore(req.getStartTime())) {
            throw new IllegalArgumentException("End time must be after start time");
        }

        var station = stationRepository.findById(req.getStationId())
                .orElseThrow(() -> new NoSuchElementException("Station not found"));

        Patrol patrol = Patrol.builder()
                .title(req.getTitle())
                .beatName(req.getBeatName())
                .station(station)
                .plannedBy(planner)
                .startTime(req.getStartTime())
                .endTime(req.getEndTime())
                .notes(req.getNotes())
                .build();

        // Attach waypoints
        if (req.getWaypoints() != null) {
            IntStream.range(0, req.getWaypoints().size()).forEach(i -> {
                var wp = req.getWaypoints().get(i);
                patrol.getWaypoints().add(PatrolWaypoint.builder()
                        .patrol(patrol)
                        .seqNo(i + 1)
                        .name(wp.getName())
                        .lat(wp.getLat())
                        .lng(wp.getLng())
                        .radiusM(wp.getRadiusM())
                        .build());
            });
        }

        Patrol saved = patrolRepository.save(patrol);
        auditService.record("PATROL", saved.getId(), "CREATED",
                planner.getId(), null, Map.of("title", saved.getTitle(), "status", "PLANNED"));

        log.info("Patrol {} created by {}", saved.getId(), planner.getBadgeNo());
        return toResponse(saved, List.of());
    }

    // ── Read ───────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<PatrolResponse> listByStation(UUID stationId, PatrolStatus status) {
        List<Patrol> patrols = status != null
                ? patrolRepository.findByStation_IdAndStatusOrderByStartTimeDesc(stationId, status)
                : patrolRepository.findByStation_IdOrderByStartTimeDesc(stationId);

        return patrols.stream().map(p -> {
            var assignments = assignmentRepository.findByPatrol_Id(p.getId());
            return toResponse(p, assignments);
        }).toList();
    }

    @Transactional(readOnly = true)
    public PatrolResponse getById(UUID id) {
        Patrol patrol = findOrThrow(id);
        var assignments = assignmentRepository.findByPatrol_Id(id);
        return toResponse(patrol, assignments);
    }

    // ── Assign Officers ────────────────────────────────────────

    public PatrolResponse assignOfficers(UUID patrolId, AssignOfficersRequest req, User actor) {
        Patrol patrol = findOrThrow(patrolId);

        if (patrol.getStatus() == PatrolStatus.COMPLETED ||
            patrol.getStatus() == PatrolStatus.CANCELLED) {
            throw new IllegalStateException("Cannot assign officers to a " + patrol.getStatus() + " patrol");
        }

        List<Assignment> created = new ArrayList<>();
        for (var shift : req.getAssignments()) {
            User officer = userRepository.findById(shift.getOfficerId())
                    .orElseThrow(() -> new NoSuchElementException("Officer not found: " + shift.getOfficerId()));

            // Idempotent: skip if already assigned
            if (assignmentRepository.findByOfficer_IdAndPatrol_Id(officer.getId(), patrolId).isPresent()) {
                log.debug("Officer {} already assigned to patrol {}, skipping", officer.getBadgeNo(), patrolId);
                continue;
            }

            Assignment a = Assignment.builder()
                    .officer(officer)
                    .patrol(patrol)
                    .shiftStart(shift.getShiftStart())
                    .shiftEnd(shift.getShiftEnd())
                    .build();
            created.add(assignmentRepository.save(a));
        }

        auditService.record("PATROL", patrolId, "OFFICERS_ASSIGNED", actor.getId(),
                null, Map.of("count", created.size()));

        return toResponse(patrol, assignmentRepository.findByPatrol_Id(patrolId));
    }

    // ── Status Transitions ─────────────────────────────────────

    public PatrolResponse activate(UUID patrolId, User actor) {
        return transition(patrolId, PatrolStatus.PLANNED, PatrolStatus.ACTIVE, "ACTIVATED", actor);
    }

    public PatrolResponse close(UUID patrolId, User actor) {
        Patrol patrol = findOrThrow(patrolId);

        if (patrol.getStatus() != PatrolStatus.ACTIVE) {
            throw new IllegalStateException("Only ACTIVE patrols can be closed");
        }

        // Mark unattended officers as ABSENT
        assignmentRepository.findByPatrol_Id(patrolId).stream()
                .filter(a -> a.getStatus() == AssignmentStatus.ASSIGNED)
                .forEach(a -> {
                    a.setStatus(AssignmentStatus.ABSENT);
                    assignmentRepository.save(a);
                });

        patrol.setStatus(PatrolStatus.COMPLETED);
        patrolRepository.save(patrol);

        auditService.record("PATROL", patrolId, "CLOSED", actor.getId(),
                Map.of("status", "ACTIVE"), Map.of("status", "COMPLETED"));

        log.info("Patrol {} closed by {}", patrolId, actor.getBadgeNo());
        return toResponse(patrol, assignmentRepository.findByPatrol_Id(patrolId));
    }

    public PatrolResponse cancel(UUID patrolId, User actor) {
        return transition(patrolId, PatrolStatus.PLANNED, PatrolStatus.CANCELLED, "CANCELLED", actor);
    }

    // ── Private Helpers ────────────────────────────────────────

    private PatrolResponse transition(UUID patrolId, PatrolStatus from,
                                       PatrolStatus to, String action, User actor) {
        Patrol patrol = findOrThrow(patrolId);
        if (patrol.getStatus() != from) {
            throw new IllegalStateException(
                "Cannot transition patrol from " + patrol.getStatus() + " to " + to);
        }
        String oldStatus = patrol.getStatus().name();
        patrol.setStatus(to);
        patrolRepository.save(patrol);

        auditService.record("PATROL", patrolId, action, actor.getId(),
                Map.of("status", oldStatus), Map.of("status", to.name()));

        return toResponse(patrol, assignmentRepository.findByPatrol_Id(patrolId));
    }

    private Patrol findOrThrow(UUID id) {
        return patrolRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Patrol not found: " + id));
    }

    PatrolResponse toResponse(Patrol p, List<Assignment> assignments) {
        var waypoints = p.getWaypoints().stream()
                .map(w -> PatrolResponse.WaypointResponse.builder()
                        .id(w.getId())
                        .seqNo(w.getSeqNo())
                        .name(w.getName())
                        .lat(w.getLat())
                        .lng(w.getLng())
                        .radiusM(w.getRadiusM())
                        .build())
                .toList();

        var assignmentResponses = assignments.stream()
                .map(a -> PatrolResponse.AssignmentResponse.builder()
                        .assignmentId(a.getId())
                        .officerId(a.getOfficer().getId())
                        .officerName(a.getOfficer().getFullName())
                        .badgeNo(a.getOfficer().getBadgeNo())
                        .shiftStart(a.getShiftStart())
                        .shiftEnd(a.getShiftEnd())
                        .status(a.getStatus().name())
                        .checkedInAt(a.getCheckedInAt())
                        .checkedOutAt(a.getCheckedOutAt())
                        .build())
                .toList();

        return PatrolResponse.builder()
                .id(p.getId())
                .title(p.getTitle())
                .beatName(p.getBeatName())
                .stationId(p.getStation().getId())
                .stationName(p.getStation().getName())
                .plannedBy(p.getPlannedBy().getFullName())
                .startTime(p.getStartTime())
                .endTime(p.getEndTime())
                .status(p.getStatus().name())
                .notes(p.getNotes())
                .createdAt(p.getCreatedAt())
                .waypoints(waypoints)
                .assignments(assignmentResponses)
                .build();
    }
}
