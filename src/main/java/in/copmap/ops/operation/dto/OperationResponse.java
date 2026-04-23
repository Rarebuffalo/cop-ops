package in.copmap.ops.operation.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Data
@Builder
public class OperationResponse {
    private UUID    id;
    private String  type;
    private String  title;
    private String  description;
    private String  locationName;
    private BigDecimal lat;
    private BigDecimal lng;
    private UUID    stationId;
    private String  stationName;
    private String  plannedBy;
    private Instant startTime;
    private Instant endTime;
    private String  status;
    private Instant createdAt;
    private List<PicketResponse> pickets;

    @Data
    @Builder
    public static class PicketResponse {
        private UUID       id;
        private String     name;
        private BigDecimal lat;
        private BigDecimal lng;
        private int        capacity;
        private List<AssignedOfficer> assignedOfficers;
    }

    @Data
    @Builder
    public static class AssignedOfficer {
        private UUID    assignmentId;
        private UUID    officerId;
        private String  officerName;
        private String  badgeNo;
        private String  status;
        private Instant checkedInAt;
    }
}
