package in.copmap.ops.tracking.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.util.UUID;

@Data
public class LocationPingRequest {

    @NotNull
    private BigDecimal lat;

    @NotNull
    private BigDecimal lng;

    private Float accuracyM;

    /** Officer sets this when actively on duty */
    private UUID operationId;
    private UUID patrolId;
}
