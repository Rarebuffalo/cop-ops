package in.copmap.ops.auth.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class LoginRequest {
    @NotBlank(message = "Badge number is required")
    private String badgeNo;

    @NotBlank(message = "Password is required")
    private String password;
}
