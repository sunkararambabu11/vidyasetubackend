
package com.vidyasetu.auth.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.vidyasetu.auth.dto.LoginRequest;
import com.vidyasetu.auth.dto.LoginResponse;
import com.vidyasetu.auth.dto.PasswordResetRequest;
import com.vidyasetu.auth.dto.RefreshTokenRequest;
import com.vidyasetu.auth.dto.RegisterRequest;
import com.vidyasetu.auth.dto.UserResponse;
import com.vidyasetu.auth.model.UserRole;
import com.vidyasetu.auth.service.AuthService;

import jakarta.validation.Valid;

@Validated
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    // Common registration API
    @PostMapping("/register")
    public ResponseEntity<UserResponse> register(
            @Valid @RequestBody RegisterRequest request,
            Authentication authentication) {

        UserResponse response;

        if (request.role() == UserRole.ADMIN) {

            boolean isAdmin = authentication != null
                    && authentication.isAuthenticated()
                    && authentication.getAuthorities().stream()
                            .anyMatch(authority ->
                                    "ROLE_ADMIN".equals(authority.getAuthority()));

            if (!isAdmin) {
                throw new AccessDeniedException(
                        "Only ADMIN users can create ADMIN accounts.");
            }

            response = authService.registerAdmin(request);

        } else {
            response = authService.register(request);
        }

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    // Common login for STUDENT, TEACHER and ADMIN
    @PostMapping("/login")
    public LoginResponse login(
            @Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    // Refresh access token
    @PostMapping("/refresh")
    public LoginResponse refresh(
            @Valid @RequestBody RefreshTokenRequest request) {
        return authService.refresh(request);
    }

    // Get logged-in user's profile
    @GetMapping("/profile")
    public UserResponse profile(
            @AuthenticationPrincipal String userId) {
        return authService.profile(userId);
    }

    // Reset password
    @PostMapping("/reset-password")
    public ResponseEntity<Void> resetPassword(
            @AuthenticationPrincipal String userId,
            @Valid @RequestBody PasswordResetRequest request) {

        authService.resetPassword(userId, request);
        return ResponseEntity.noContent().build();
    }
}
