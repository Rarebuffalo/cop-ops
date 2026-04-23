package in.copmap.ops.tracking.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.util.UUID;

@Data
public class WaypointCheckinRequest {

    @NotNull(message = "Waypoint ID is required")
    private UUID waypointId;

    @NotNull
    private BigDecimal lat;

    @NotNull
    private BigDecimal lng;

    private String notes;
}
