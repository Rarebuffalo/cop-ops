package in.copmap.ops.patrol.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Data
public class AssignOfficersRequest {

    @NotEmpty(message = "At least one officer must be assigned")
    private List<OfficerShift> assignments;

    @Data
    public static class OfficerShift {
        @NotNull
        private UUID officerId;

        private Instant shiftStart;
        private Instant shiftEnd;
    }
}
