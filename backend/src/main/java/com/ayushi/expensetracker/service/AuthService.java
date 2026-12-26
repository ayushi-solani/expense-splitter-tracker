package com.ayushi.expensetracker.service;

import com.ayushi.expensetracker.config.JwtUtil;
import com.ayushi.expensetracker.dto.AuthResponse;
import com.ayushi.expensetracker.dto.LoginRequest;
import com.ayushi.expensetracker.dto.RegisterRequest;
import com.ayushi.expensetracker.entity.User;
import com.ayushi.expensetracker.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private static final long RESET_TOKEN_TTL_MS = 30 * 60 * 1000L; // 30 minutes
    private static final String INVALID_RESET = "This reset link is invalid or has expired";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, JwtUtil jwtUtil) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
    }

    public AuthResponse register(RegisterRequest request) {
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new IllegalArgumentException("Email already exists!");
        }

        User user = new User(
                request.getEmail(),
                passwordEncoder.encode(request.getPassword()),
                request.getName()
        );
        User saved = userRepository.save(user);

        String token = jwtUtil.generateToken(saved.getEmail(), saved.getId());

        return new AuthResponse(saved.getId(), saved.getEmail(), saved.getName(), "Registration successful", token);
    }

    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByEmail(request.getEmail())
                .orElseThrow(() -> new IllegalArgumentException("Invalid email or password!"));

        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            throw new IllegalArgumentException("Invalid email or password!");
        }

        String token = jwtUtil.generateToken(user.getEmail(), user.getId());

        return new AuthResponse(user.getId(), user.getEmail(), user.getName(), "Login successful", token);
    }

    /**
     * Never says whether the email exists. For a real account it creates a reset token.
     * There is no email service yet, so the token is printed to the server log (development only).
     * Before deploying, send it by email instead of logging it.
     */
    public void forgotPassword(String email) {
        userRepository.findByEmail(email).ifPresent(user -> {
            String token = jwtUtil.generateResetToken(
                    user.getEmail(), fingerprint(user.getPasswordHash()), RESET_TOKEN_TTL_MS);
            log.info("PASSWORD RESET (development only) for {}. Send this token to POST /api/auth/reset-password: {}",
                    user.getEmail(), token);
        });
    }

    public void resetPassword(String token, String newPassword) {
        JwtUtil.ResetClaims claims = jwtUtil.parseResetToken(token);

        User user = userRepository.findByEmail(claims.email())
                .orElseThrow(() -> new IllegalArgumentException(INVALID_RESET));

        // The token was made for the old password, so it only works once
        if (!fingerprint(user.getPasswordHash()).equals(claims.fingerprint())) {
            throw new IllegalArgumentException(INVALID_RESET);
        }

        user.setPasswordHash(passwordEncoder.encode(newPassword));
        userRepository.save(user);
    }

    public void changePassword(String email, String currentPassword, String newPassword) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            throw new IllegalArgumentException("Current password is incorrect");
        }
        if (currentPassword.equals(newPassword)) {
            throw new IllegalArgumentException("The new password must be different from the current one");
        }

        user.setPasswordHash(passwordEncoder.encode(newPassword));
        userRepository.save(user);
    }

    private static String fingerprint(String passwordHash) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(passwordHash.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest).substring(0, 16);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }
}