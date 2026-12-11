package com.carboncredit.security;

import com.carboncredit.entity.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

/**
 * Service for generating, parsing, and validating JSON Web Tokens (JWT).
 * Uses HMAC-SHA with a secret configured via environment properties.
 *
 * NOTE: Tokens and secrets must NEVER be logged.
 */
@Service
public class JwtService {

    private static final Logger logger = LoggerFactory.getLogger(JwtService.class);

    private final SecretKey signingKey;
    private final long expirationMs;

    public JwtService(
            @Value("${app.jwt.secret}") String secret,
            @Value("${app.jwt.expiration-ms:86400000}") long expirationMs) {
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalArgumentException("JWT secret must be at least 256 bits (32 bytes) in length");
        }
        this.signingKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expirationMs = expirationMs;
    }

    /**
     * Generates a standard JWT token for an authenticated user principal.
     */
    public String generateToken(UserPrincipal principal) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("userId", principal.getId());
        claims.put("email", principal.getEmail());
        claims.put("role", principal.getRole().name());
        if (principal.getCompanyId() != null) {
            claims.put("companyId", principal.getCompanyId());
        }

        return buildToken(claims, principal.getEmail(), expirationMs);
    }

    /**
     * Generates a standard JWT token for a User entity.
     */
    public String generateToken(User user) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("userId", user.getId());
        claims.put("email", user.getEmail());
        claims.put("role", user.getRole().name());
        if (user.getCompany() != null) {
            claims.put("companyId", user.getCompany().getId());
        }

        return buildToken(claims, user.getEmail(), expirationMs);
    }

    /**
     * Builds a JWT with custom claims, subject, and duration in milliseconds.
     * Useful for testing expired or short-lived tokens.
     */
    public String buildToken(Map<String, Object> extraClaims, String subject, long durationMs) {
        Instant now = Instant.now();
        Instant expiry = now.plusMillis(durationMs);

        return Jwts.builder()
                .claims(extraClaims)
                .subject(subject)
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiry))
                .signWith(signingKey)
                .compact();
    }

    /**
     * Validates that a token has a valid signature and has not expired.
     */
    public boolean validateToken(String token) {
        try {
            Claims claims = extractClaims(token);
            return claims.getExpiration().after(new Date());
        } catch (ExpiredJwtException e) {
            logger.warn("JWT validation failed: token has expired");
            return false;
        } catch (JwtException | IllegalArgumentException e) {
            logger.warn("JWT validation failed: {}", e.getMessage());
            return false;
        }
    }

    /**
     * Extracts all claims from a token.
     */
    public Claims extractClaims(String token) {
        return Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    /**
     * Extracts subject / email from token.
     */
    public String extractEmail(String token) {
        return extractClaims(token).getSubject();
    }

    /**
     * Extracts user ID claim from token.
     */
    public Long extractUserId(String token) {
        Object userId = extractClaims(token).get("userId");
        if (userId instanceof Number) {
            return ((Number) userId).longValue();
        }
        return userId != null ? Long.parseLong(userId.toString()) : null;
    }

    /**
     * Extracts role claim from token.
     */
    public String extractRole(String token) {
        Object role = extractClaims(token).get("role");
        return role != null ? role.toString() : null;
    }

    /**
     * Extracts company ID claim from token.
     */
    public Long extractCompanyId(String token) {
        Object companyId = extractClaims(token).get("companyId");
        if (companyId instanceof Number) {
            return ((Number) companyId).longValue();
        }
        return companyId != null ? Long.parseLong(companyId.toString()) : null;
    }

    public long getExpirationMs() {
        return expirationMs;
    }
}
