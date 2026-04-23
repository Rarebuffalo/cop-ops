package in.copmap.ops.patrol.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Data
public class CreatePatrolRequest {

    @NotBlank(message = "Title is required")
    @Size(max = 200)
    private String title;

    @Size(max = 100)
    private String beatName;

    @NotNull(message = "Station ID is required")
    private UUID stationId;

    @NotNull(message = "Start time is required")
    private Instant startTime;

    @NotNull(message = "End time is required")
    private Instant endTime;

    private String notes;

    @Valid
    private List<WaypointRequest> waypoints;

    @Data
    public static class WaypointRequest {
        @NotBlank
        @Size(max = 100)
        private String name;

        @NotNull
        private BigDecimal lat;

        @NotNull
        private BigDecimal lng;

        @Min(10) @Max(500)
        private int radiusM = 50;
    }
}
