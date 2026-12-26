package com.ayushi.expensetracker.config;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.util.Date;

@Component
public class JwtUtil {

    private static final String PURPOSE_CLAIM = "purpose";
    private static final String RESET_PURPOSE = "password-reset";
    private static final String FINGERPRINT_CLAIM = "pwf";

    @Value("${app.jwt.secret}")
    private String secret;

    @Value("${app.jwt.expiration-ms}")
    private long expirationMs;

    public record ResetClaims(String email, String fingerprint) {}

    private SecretKey getSigningKey() {
        return Keys.hmacShaKeyFor(secret.getBytes());
    }

    public String generateToken(String email, Long userId) {
        Date now = new Date();
        Date expiry = new Date(now.getTime() + expirationMs);

        return Jwts.builder()
                .subject(email)
                .claim("userId", userId)
                .issuedAt(now)
                .expiration(expiry)
                .signWith(getSigningKey(), SignatureAlgorithm.HS256)
                .compact();
    }

    /**
     * A short-lived token for the "forgot password" link. The fingerprint ties it to the current
     * password, so it stops working as soon as the password changes.
     */
    public String generateResetToken(String email, String fingerprint, long ttlMs) {
        Date now = new Date();

        return Jwts.builder()
                .subject(email)
                .claim(PURPOSE_CLAIM, RESET_PURPOSE)
                .claim(FINGERPRINT_CLAIM, fingerprint)
                .issuedAt(now)
                .expiration(new Date(now.getTime() + ttlMs))
                .signWith(getSigningKey(), SignatureAlgorithm.HS256)
                .compact();
    }

    public ResetClaims parseResetToken(String token) {
        try {
            Claims claims = parseClaims(token);
            String purpose = claims.get(PURPOSE_CLAIM, String.class);
            String fingerprint = claims.get(FINGERPRINT_CLAIM, String.class);
            if (!RESET_PURPOSE.equals(purpose) || fingerprint == null) {
                throw new IllegalArgumentException("not a reset token");
            }
            return new ResetClaims(claims.getSubject(), fingerprint);
        } catch (JwtException | IllegalArgumentException e) {
            throw new IllegalArgumentException("This reset link is invalid or has expired");
        }
    }

    public String extractEmail(String token) {
        return parseClaims(token).getSubject();
    }

    public Long extractUserId(String token) {
        return parseClaims(token).get("userId", Long.class);
    }

    /** True only for normal login tokens. Reset tokens are rejected here. */
    public boolean isTokenValid(String token) {
        try {
            Claims claims = parseClaims(token);
            return claims.get(PURPOSE_CLAIM) == null && claims.getExpiration().after(new Date());
        } catch (Exception e) {
            return false;
        }
    }

    private Claims parseClaims(String token) {
        return Jwts.parser()
                .verifyWith(getSigningKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}