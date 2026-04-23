package in.copmap.ops.operation.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Data
public class AssignToPicketRequest {

    @NotEmpty
    private List<OfficerPicketAssignment> assignments;

    @Data
    public static class OfficerPicketAssignment {
        @NotNull
        private UUID officerId;

        @NotNull
        private UUID picketId;

        private Instant shiftStart;
        private Instant shiftEnd;
    }
}
