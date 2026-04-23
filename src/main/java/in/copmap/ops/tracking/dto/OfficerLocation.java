package in.copmap.ops.tracking.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Represents a single officer's live location for the map broadcast.
 * Serialised to JSON and pushed via WebSocket to supervisor dashboards.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OfficerLocation {
    private UUID       officerId;
    private String     officerName;
    private String     badgeNo;
    private BigDecimal lat;
    private BigDecimal lng;
    private Instant    lastPing;
    private String     dutyStatus;  // ON_DUTY, ASSIGNED, etc.
    private UUID       operationId;
    private UUID       patrolId;
}
