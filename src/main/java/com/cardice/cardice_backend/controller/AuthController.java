package com.cardice.cardice_backend.controller;

import com.cardice.cardice_backend.dto.Dtos.AuthResponse;
import com.cardice.cardice_backend.dto.Dtos.ForgotPasswordRequest;
import com.cardice.cardice_backend.dto.Dtos.LoginRequest;
import com.cardice.cardice_backend.dto.Dtos.RegisterRequest;
import com.cardice.cardice_backend.dto.Dtos.ResetPasswordRequest;
import com.cardice.cardice_backend.service.AuthService;
import com.cardice.cardice_backend.service.PasswordResetService;

import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AuthController {

    private final AuthService authService;

    private final PasswordResetService passwordResetService;

    public AuthController(AuthService authService, PasswordResetService passwordResetService) {
        this.authService = authService;
        this.passwordResetService = passwordResetService;
    }

    @PostMapping("/auth/register")
    public AuthResponse register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request);
    }

    @PostMapping("/auth/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @PostMapping("/auth/forgot-password")
    public void forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        passwordResetService.request(request.email());
    }

    @PostMapping("/auth/reset-password")
    public void resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        passwordResetService.reset(request.email(), request.code(), request.password());
    }

    @PostMapping("/auth/logout")
    public void logout(@RequestHeader("Authorization") String authorization) {
        authService.logout(authorization);
    }
}
