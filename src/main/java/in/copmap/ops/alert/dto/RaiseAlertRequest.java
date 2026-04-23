package in.copmap.ops.alert.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.UUID;

@Data
public class RaiseAlertRequest {

    @NotBlank(message = "Alert type is required")
    private String type;   // SOS, SUSPICIOUS_ACTIVITY, CROWD_SURGE, VEHICLE_FLAGGED, OFFICER_OVERDUE, OTHER

    @NotBlank(message = "Severity is required")
    private String severity;  // LOW, MEDIUM, HIGH, CRITICAL

    private String message;

    /** One of these should be set */
    private UUID operationId;
    private UUID patrolId;

    @NotNull(message = "Station ID is required")
    private UUID stationId;
}
