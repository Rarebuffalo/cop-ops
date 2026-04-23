package in.copmap.ops.alert.dto;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.UUID;

@Data
@Builder
public class AlertResponse {
    private UUID    id;
    private String  type;
    private String  severity;
    private String  status;
    private String  message;
    private UUID    operationId;
    private UUID    patrolId;
    private UUID    stationId;
    private String  raisedByName;
    private String  raisedByBadge;
    private Instant raisedAt;
    private Instant resolvedAt;
}
