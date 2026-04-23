package in.copmap.ops.auth.service;

import in.copmap.ops.auth.dto.LoginRequest;
import in.copmap.ops.auth.dto.RefreshRequest;
import in.copmap.ops.auth.dto.TokenResponse;
import in.copmap.ops.auth.util.JwtUtil;
import in.copmap.ops.user.domain.User;
import in.copmap.ops.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.UUID;

/**
 * Authentication service:
 *  - login:   validates badge/password, issues JWT pair, stores refresh in Redis
 *  - refresh: validates refresh token via Redis, issues new access token
 *  - logout:  removes refresh token from Redis (token blacklisting)
 *
 * Redis key format:
 *   refresh:{userId}  →  refreshTokenString  (TTL = 7 days)
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final AuthenticationManager    authenticationManager;
    private final JwtUtil                  jwtUtil;
    private final UserRepository           userRepository;
    private final StringRedisTemplate      redisTemplate;

    @Value("${security.jwt.access-expiry-ms}")
    private long accessExpiryMs;

    @Value("${security.jwt.refresh-expiry-ms}")
    private long refreshExpiryMs;

    public TokenResponse login(LoginRequest request) {
        // Spring Security validates password via DaoAuthenticationProvider
        Authentication auth = authenticationManager.authenticate(
            new UsernamePasswordAuthenticationToken(
                getBadgeAsUserId(request.getBadgeNo()),
                request.getPassword()
            )
        );

        User user = (User) auth.getPrincipal();
        return issueTokenPair(user);
    }

    public TokenResponse refresh(RefreshRequest request) {
        String token = request.getRefreshToken();

        if (!jwtUtil.isValid(token)) {
            throw new IllegalArgumentException("Invalid or expired refresh token");
        }

        String userId = jwtUtil.extractUserId(token);
        String stored = redisTemplate.opsForValue().get(refreshKey(userId));

        if (!token.equals(stored)) {
            throw new IllegalArgumentException("Refresh token not found or already rotated");
        }

        User user = userRepository.findById(UUID.fromString(userId))
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));

        return issueTokenPair(user);
    }

    public void logout(String userId) {
        redisTemplate.delete(refreshKey(userId));
        log.debug("Logged out user {}", userId);
    }

    // ── Private helpers ─────────────────────────────────────────

    private TokenResponse issueTokenPair(User user) {
        String userId = user.getId().toString();
        String role   = user.getRole().name();

        String access  = jwtUtil.generateAccessToken(user.getId(), role);
        String refresh = jwtUtil.generateRefreshToken(user.getId(), role);

        // Store refresh token in Redis; old token is overwritten (rotation)
        redisTemplate.opsForValue().set(
            refreshKey(userId), refresh,
            Duration.ofMillis(refreshExpiryMs)
        );

        return TokenResponse.builder()
                .accessToken(access)
                .refreshToken(refresh)
                .expiresInMs(accessExpiryMs)
                .user(buildUserInfo(user))
                .build();
    }

    private TokenResponse.UserInfo buildUserInfo(User user) {
        return TokenResponse.UserInfo.builder()
                .id(user.getId())
                .badgeNo(user.getBadgeNo())
                .fullName(user.getFullName())
                .role(user.getRole().name())
                .stationName(user.getStation() != null ? user.getStation().getName() : null)
                .build();
    }

    /**
     * AuthenticationManager calls UserDetailsService.loadUserByUsername(username).
     * Our username = userId (UUID). So we look up the user by badge to get their UUID.
     */
    private String getBadgeAsUserId(String badgeNo) {
        return userRepository.findByBadgeNo(badgeNo)
                .map(u -> u.getId().toString())
                .orElseThrow(() -> new UsernameNotFoundException("Officer not found: " + badgeNo));
    }

    private String refreshKey(String userId) {
        return "refresh:" + userId;
    }
}
