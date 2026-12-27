
package com.vidyasetu.auth.controller;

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
import com.vidyasetu.auth.dto.ForgotPasswordRequest;
import com.vidyasetu.auth.dto.PasswordResetRequest;
import com.vidyasetu.auth.dto.RefreshTokenRequest;
import com.vidyasetu.auth.dto.RegisterRequest;
import com.vidyasetu.auth.dto.ResetPasswordWithTokenRequest;
import com.vidyasetu.auth.dto.SignupResponse;
import com.vidyasetu.auth.dto.SignupVerificationRequest;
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
    public ResponseEntity<SignupResponse> register(
            @Valid @RequestBody RegisterRequest request,
            Authentication authentication) {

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

            authService.registerAdmin(request);
            return ResponseEntity.ok(new SignupResponse("Account created successfully."));

        } else {
            authService.beginRegistration(request);
        }

        return ResponseEntity.accepted().body(
                new SignupResponse("If this email can be registered, a verification code has been sent."));
    }

    @PostMapping("/verify-registration")
    public SignupResponse verifyRegistration(
            @Valid @RequestBody SignupVerificationRequest request) {
        authService.verifyRegistration(request);
        return new SignupResponse("Account created successfully.");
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

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @Valid @RequestBody RefreshTokenRequest request) {
        authService.logout(request);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<Void> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        authService.forgotPassword(request);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/reset-password-token")
    public ResponseEntity<Void> resetPasswordWithToken(
            @Valid @RequestBody ResetPasswordWithTokenRequest request) {
        authService.resetPasswordWithToken(request);
        return ResponseEntity.noContent().build();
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
