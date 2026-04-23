package in.copmap.ops.auth.util;

import io.jsonwebtoken.*;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.util.Date;
import java.util.Map;
import java.util.UUID;

/**
 * JWT generation and validation utility.
 *
 * Claims embedded in the token:
 *   sub  = userId (UUID string)
 *   role = user role (OFFICER, SHO, SUPERVISOR, ADMIN)
 *   jti  = unique token ID (used for refresh token revocation lookup)
 */
@Slf4j
@Component
public class JwtUtil {

    private final SecretKey key;
    private final long accessExpiryMs;
    private final long refreshExpiryMs;

    public JwtUtil(
            @Value("${security.jwt.secret}") String secret,
            @Value("${security.jwt.access-expiry-ms}") long accessExpiryMs,
            @Value("${security.jwt.refresh-expiry-ms}") long refreshExpiryMs) {
        // Ensure the secret is at least 256 bits for HS256
        byte[] keyBytes = secret.getBytes();
        if (keyBytes.length < 32) {
            throw new IllegalArgumentException("JWT secret must be at least 32 characters (256 bits)");
        }
        this.key = Keys.hmacShaKeyFor(keyBytes);
        this.accessExpiryMs = accessExpiryMs;
        this.refreshExpiryMs = refreshExpiryMs;
    }

    public String generateAccessToken(UUID userId, String role) {
        return buildToken(userId.toString(), role, accessExpiryMs, "ACCESS");
    }

    public String generateRefreshToken(UUID userId, String role) {
        return buildToken(userId.toString(), role, refreshExpiryMs, "REFRESH");
    }

    private String buildToken(String subject, String role, long expiryMs, String tokenType) {
        Date now = new Date();
        return Jwts.builder()
                .subject(subject)
                .id(UUID.randomUUID().toString())
                .issuedAt(now)
                .expiration(new Date(now.getTime() + expiryMs))
                .claims(Map.of("role", role, "type", tokenType))
                .signWith(key)
                .compact();
    }

    public Claims extractAllClaims(String token) {
        return Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public String extractUserId(String token) {
        return extractAllClaims(token).getSubject();
    }

    public String extractRole(String token) {
        return (String) extractAllClaims(token).get("role");
    }

    public String extractJti(String token) {
        return extractAllClaims(token).getId();
    }

    public boolean isValid(String token) {
        try {
            extractAllClaims(token);
            return true;
        } catch (JwtException | IllegalArgumentException e) {
            log.debug("JWT validation failed: {}", e.getMessage());
            return false;
        }
    }

    public boolean isExpired(String token) {
        try {
            return extractAllClaims(token).getExpiration().before(new Date());
        } catch (ExpiredJwtException e) {
            return true;
        }
    }
}
