package in.copmap.ops.patrol.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Data
@Builder
public class PatrolResponse {
    private UUID    id;
    private String  title;
    private String  beatName;
    private String  stationName;
    private UUID    stationId;
    private String  plannedBy;
    private Instant startTime;
    private Instant endTime;
    private String  status;
    private String  notes;
    private Instant createdAt;
    private List<WaypointResponse> waypoints;
    private List<AssignmentResponse> assignments;

    @Data
    @Builder
    public static class WaypointResponse {
        private UUID       id;
        private int        seqNo;
        private String     name;
        private BigDecimal lat;
        private BigDecimal lng;
        private int        radiusM;
    }

    @Data
    @Builder
    public static class AssignmentResponse {
        private UUID    assignmentId;
        private UUID    officerId;
        private String  officerName;
        private String  badgeNo;
        private Instant shiftStart;
        private Instant shiftEnd;
        private String  status;
        private Instant checkedInAt;
        private Instant checkedOutAt;
    }
}
