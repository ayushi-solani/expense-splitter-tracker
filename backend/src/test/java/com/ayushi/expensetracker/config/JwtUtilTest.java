package com.ayushi.expensetracker.config;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtUtilTest {

    private final JwtUtil jwtUtil = new JwtUtil();

    JwtUtilTest() {
        ReflectionTestUtils.setField(jwtUtil, "secret", "a-test-secret-that-is-comfortably-longer-than-32-bytes");
        ReflectionTestUtils.setField(jwtUtil, "expirationMs", 3_600_000L);
    }

    @Test
    void normalLoginTokenIsValid() {
        String token = jwtUtil.generateToken("a@test.com", 1L);

        assertTrue(jwtUtil.isTokenValid(token));
        assertEquals("a@test.com", jwtUtil.extractEmail(token));
    }

    @Test
    void resetTokenCannotBeUsedToLogIn() {
        String reset = jwtUtil.generateResetToken("a@test.com", "abc123", 60_000L);

        assertFalse(jwtUtil.isTokenValid(reset));
    }

    @Test
    void resetTokenCarriesTheEmailAndFingerprint() {
        String reset = jwtUtil.generateResetToken("a@test.com", "abc123", 60_000L);

        JwtUtil.ResetClaims claims = jwtUtil.parseResetToken(reset);

        assertEquals("a@test.com", claims.email());
        assertEquals("abc123", claims.fingerprint());
    }

    @Test
    void loginTokenIsNotAcceptedAsAResetToken() {
        String login = jwtUtil.generateToken("a@test.com", 1L);

        assertThrows(IllegalArgumentException.class, () -> jwtUtil.parseResetToken(login));
    }

    @Test
    void expiredResetTokenIsRejected() {
        String expired = jwtUtil.generateResetToken("a@test.com", "abc123", -1_000L);

        assertThrows(IllegalArgumentException.class, () -> jwtUtil.parseResetToken(expired));
    }

    @Test
    void garbageIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> jwtUtil.parseResetToken("not-a-token"));
    }
}