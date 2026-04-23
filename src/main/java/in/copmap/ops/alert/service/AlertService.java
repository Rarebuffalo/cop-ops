package in.copmap.ops.alert.service;

import in.copmap.ops.alert.domain.Alert;
import in.copmap.ops.alert.domain.AlertType;
import in.copmap.ops.alert.dto.AlertResponse;
import in.copmap.ops.alert.dto.RaiseAlertRequest;
import in.copmap.ops.alert.repository.AlertRepository;
import in.copmap.ops.user.domain.User;
import in.copmap.ops.user.repository.StationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class AlertService {

    private final AlertRepository       alertRepository;
    private final StationRepository     stationRepository;
    private final SimpMessagingTemplate messagingTemplate;

    public AlertResponse raise(RaiseAlertRequest req, User officer) {
        AlertType type;
        try {
            type = AlertType.valueOf(req.getType().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid alert type: " + req.getType());
        }

        var station = stationRepository.findById(req.getStationId())
                .orElseThrow(() -> new NoSuchElementException("Station not found"));

        Alert alert = Alert.builder()
                .type(type)
                .severity(req.getSeverity().toUpperCase())
                .message(req.getMessage())
                .station(station)
                .raisedBy(officer)
                .operationId(req.getOperationId())
                .patrolId(req.getPatrolId())
                .build();

        Alert saved = alertRepository.save(alert);
        AlertResponse response = toResponse(saved);

        // Push immediately to all supervisors watching this station
        messagingTemplate.convertAndSend(
            "/topic/station/" + station.getId() + "/alerts",
            response
        );

        log.warn("ALERT raised: type={} severity={} by={} station={}",
                type, req.getSeverity(), officer.getBadgeNo(), station.getName());

        return response;
    }

    @Transactional(readOnly = true)
    public List<AlertResponse> listByStation(UUID stationId, String status) {
        List<Alert> alerts = status != null
                ? alertRepository.findByStation_IdAndStatusOrderByRaisedAtDesc(stationId, status.toUpperCase())
                : alertRepository.findByStation_IdOrderByRaisedAtDesc(stationId);
        return alerts.stream().map(this::toResponse).toList();
    }

    public AlertResponse acknowledge(UUID alertId, User actor) {
        Alert alert = findOrThrow(alertId);
        if (!"OPEN".equals(alert.getStatus())) {
            throw new IllegalStateException("Alert is already " + alert.getStatus());
        }
        alert.setStatus("ACKNOWLEDGED");
        return toResponse(alertRepository.save(alert));
    }

    public AlertResponse resolve(UUID alertId, User actor) {
        Alert alert = findOrThrow(alertId);
        alert.setStatus("RESOLVED");
        alert.setResolvedAt(Instant.now());
        return toResponse(alertRepository.save(alert));
    }

    private Alert findOrThrow(UUID id) {
        return alertRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Alert not found: " + id));
    }

    AlertResponse toResponse(Alert a) {
        return AlertResponse.builder()
                .id(a.getId())
                .type(a.getType().name())
                .severity(a.getSeverity())
                .status(a.getStatus())
                .message(a.getMessage())
                .operationId(a.getOperationId())
                .patrolId(a.getPatrolId())
                .stationId(a.getStation().getId())
                .raisedByName(a.getRaisedBy().getFullName())
                .raisedByBadge(a.getRaisedBy().getBadgeNo())
                .raisedAt(a.getRaisedAt())
                .resolvedAt(a.getResolvedAt())
                .build();
    }
}
