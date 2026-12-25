package com.tradex.auth.controller;

import com.tradex.auth.dto.AuthResponse;
import com.tradex.auth.dto.LoginRequest;
import com.tradex.auth.dto.RegisterRequest;
import com.tradex.auth.security.SecurityUtils;
import com.tradex.auth.service.AuthService;
import com.tradex.common.response.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<AuthResponse>> register(@Valid @RequestBody RegisterRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Account created successfully", authService.register(req)));
    }

    @PostMapping("/login")
    public ApiResponse<AuthResponse> login(@Valid @RequestBody LoginRequest req) {
        return ApiResponse.ok("Login successful", authService.login(req));
    }

    @PostMapping("/refresh")
    public ApiResponse<AuthResponse> refresh(@RequestBody Map<String, String> body) {
        return ApiResponse.ok(authService.refresh(body.getOrDefault("refreshToken", "")));
    }

    @PostMapping("/logout")
    public ApiResponse<Void> logout() {
        authService.logout(SecurityUtils.currentUserId());
        return ApiResponse.ok("Logged out", null);
    }

    @GetMapping("/me")
    public ApiResponse<AuthResponse.UserSummaryDto> me() {
        return ApiResponse.ok(authService.getCurrentUser(SecurityUtils.currentUserId()));
    }

    @PostMapping("/forgot-password")
    public ApiResponse<String> forgotPassword(@RequestBody Map<String, String> body) {
        return ApiResponse.ok("Password reset instructions generated for local development (no paid email gateway configured).", null);
    }

    @PostMapping("/reset-password")
    public ApiResponse<String> resetPassword() {
        return ApiResponse.ok("Use account settings while authenticated to update password in local mode.", null);
    }
}
