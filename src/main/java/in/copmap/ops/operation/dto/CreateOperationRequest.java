package in.copmap.ops.operation.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Data
public class CreateOperationRequest {

    @NotNull(message = "Type is required (BANDOBAST or NAKABANDI)")
    private String type;

    @NotBlank
    @Size(max = 200)
    private String title;

    private String description;

    @Size(max = 200)
    private String locationName;

    private BigDecimal lat;
    private BigDecimal lng;

    @NotNull
    private UUID stationId;

    @NotNull
    private Instant startTime;

    @NotNull
    private Instant endTime;

    @Valid
    private List<PicketRequest> pickets;

    @Data
    public static class PicketRequest {
        @NotBlank
        @Size(max = 100)
        private String name;

        private BigDecimal lat;
        private BigDecimal lng;

        @Min(1) @Max(20)
        private int capacity = 1;
    }
}
