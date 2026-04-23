package in.copmap.ops.auth.controller;

import in.copmap.ops.auth.dto.LoginRequest;
import in.copmap.ops.auth.dto.RefreshRequest;
import in.copmap.ops.auth.dto.TokenResponse;
import in.copmap.ops.auth.service.AuthService;
import in.copmap.ops.user.domain.User;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Tag(name = "Authentication", description = "Login, token refresh, logout")
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    @Operation(summary = "Officer login using badge number and password")
    public ResponseEntity<TokenResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }

    @PostMapping("/refresh")
    @Operation(summary = "Exchange a refresh token for a new access token")
    public ResponseEntity<TokenResponse> refresh(@Valid @RequestBody RefreshRequest request) {
        return ResponseEntity.ok(authService.refresh(request));
    }

    @PostMapping("/logout")
    @Operation(summary = "Invalidate the current session (removes refresh token from Redis)",
               security = @SecurityRequirement(name = "bearerAuth"))
    public ResponseEntity<Map<String, String>> logout(
            @AuthenticationPrincipal User currentUser) {
        authService.logout(currentUser.getId().toString());
        return ResponseEntity.ok(Map.of("message", "Logged out successfully"));
    }

    @GetMapping("/me")
    @Operation(summary = "Get the currently authenticated user's profile",
               security = @SecurityRequirement(name = "bearerAuth"))
    public ResponseEntity<TokenResponse.UserInfo> me(
            @AuthenticationPrincipal User currentUser) {
        TokenResponse.UserInfo info = TokenResponse.UserInfo.builder()
                .id(currentUser.getId())
                .badgeNo(currentUser.getBadgeNo())
                .fullName(currentUser.getFullName())
                .role(currentUser.getRole().name())
                .stationName(currentUser.getStation() != null
                    ? currentUser.getStation().getName() : null)
                .build();
        return ResponseEntity.ok(info);
    }
}
