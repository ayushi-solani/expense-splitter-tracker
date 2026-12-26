package com.ayushi.expensetracker.controller;

import com.ayushi.expensetracker.dto.AuthResponse;
import com.ayushi.expensetracker.dto.ForgotPasswordRequest;
import com.ayushi.expensetracker.dto.LoginRequest;
import com.ayushi.expensetracker.dto.MessageResponse;
import com.ayushi.expensetracker.dto.RegisterRequest;
import com.ayushi.expensetracker.dto.ResetPasswordRequest;
import com.ayushi.expensetracker.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.ok(authService.register(request));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }

    // Always answers the same way, whether or not the email is registered
    @PostMapping("/forgot-password")
    public ResponseEntity<MessageResponse> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        authService.forgotPassword(request.email());
        return ResponseEntity.ok(new MessageResponse(
                "If that email is registered, a password reset link has been generated."));
    }

    @PostMapping("/reset-password")
    public ResponseEntity<MessageResponse> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        authService.resetPassword(request.token(), request.newPassword());
        return ResponseEntity.ok(new MessageResponse("Password updated. You can log in with the new password."));
    }
}