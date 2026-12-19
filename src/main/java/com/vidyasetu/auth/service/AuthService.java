
package com.vidyasetu.auth.service;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.UUID;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.vidyasetu.auth.dto.LoginRequest;
import com.vidyasetu.auth.dto.LoginResponse;
import com.vidyasetu.auth.dto.PasswordResetRequest;
import com.vidyasetu.auth.dto.RefreshTokenRequest;
import com.vidyasetu.auth.dto.RegisterRequest;
import com.vidyasetu.auth.dto.UserResponse;
import com.vidyasetu.auth.model.UserAccount;
import com.vidyasetu.auth.model.UserRole;
import com.vidyasetu.auth.repository.UserRepository;
import com.vidyasetu.auth.service.AuthExceptions.DuplicateEmailException;
import com.vidyasetu.auth.service.AuthExceptions.InvalidCredentialsException;
import com.vidyasetu.auth.service.AuthExceptions.InvalidRefreshTokenException;
import com.vidyasetu.auth.service.AuthExceptions.InvalidRegistrationException;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService) {

        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    // Public registration: STUDENT and TEACHER only
    public UserResponse register(RegisterRequest request) {

        if (request.role() == UserRole.ADMIN) {
            throw new InvalidRegistrationException(
                    "ADMIN registration requires administrator authorization.");
        }

        return createAccount(
                request.fullName(),
                request.email(),
                request.password(),
                request.confirmPassword(),
                request.role());
    }

    // ADMIN registration: called only after ADMIN authorization
    public UserResponse registerAdmin(RegisterRequest request) {

        if (request.role() != UserRole.ADMIN) {
            throw new InvalidRegistrationException(
                    "Only ADMIN role is allowed in this operation.");
        }

        return createAccount(
                request.fullName(),
                request.email(),
                request.password(),
                request.confirmPassword(),
                UserRole.ADMIN);
    }

    // Common account creation logic
    private UserResponse createAccount(
            String fullName,
            String email,
            String password,
            String confirmPassword,
            UserRole role) {

        validatePassword(password, confirmPassword);

        UserAccount account = new UserAccount(
                UUID.randomUUID().toString(),
                fullName.trim(),
                normalizeEmail(email),
                passwordEncoder.encode(password),
                role);

        if (!userRepository.insert(account)) {
            throw new DuplicateEmailException();
        }

        return UserResponse.from(account);
    }

    private void validatePassword(
            String password,
            String confirmPassword) {

        if (!password.equals(confirmPassword)) {
            throw new InvalidRegistrationException(
                    "password and confirmPassword must match.");
        }

        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new InvalidRegistrationException(
                    "password must be at most 72 UTF-8 bytes.");
        }
    }

    // Login for STUDENT, TEACHER and ADMIN
    public LoginResponse login(LoginRequest request) {

        String email = normalizeEmail(request.email());

        UserAccount account = userRepository.findByEmail(email)
                .filter(user ->
                        passwordEncoder.matches(
                                request.password(),
                                user.passwordHash()))
                .orElseThrow(InvalidCredentialsException::new);

        return new LoginResponse(
                jwtService.issueToken(account),
                jwtService.issueRefreshToken(account),
                "Bearer",
                jwtService.expirationSeconds(),
                UserResponse.from(account));
    }

    // Refresh access token
    public LoginResponse refresh(RefreshTokenRequest request) {

        UserAccount account;

        try {
            String userId = jwtService
                    .parseRefreshToken(request.refreshToken())
                    .getSubject();

            account = userRepository.findById(userId)
                    .orElseThrow(InvalidRefreshTokenException::new);

        } catch (io.jsonwebtoken.JwtException
                | IllegalArgumentException exception) {

            throw new InvalidRefreshTokenException();
        }

        return new LoginResponse(
                jwtService.issueToken(account),
                request.refreshToken(),
                "Bearer",
                jwtService.expirationSeconds(),
                UserResponse.from(account));
    }

    // Get user profile
    public UserResponse profile(String userId) {

        return userRepository.findById(userId)
                .map(UserResponse::from)
                .orElseThrow(InvalidCredentialsException::new);
    }

    // Reset password
    public void resetPassword(
            String userId,
            PasswordResetRequest request) {

        UserAccount account = userRepository.findById(userId)
                .orElseThrow(InvalidCredentialsException::new);

        if (!passwordEncoder.matches(
                request.currentPassword(),
                account.passwordHash())) {

            throw new InvalidCredentialsException();
        }

        if (!request.newPassword().equals(request.confirmPassword())) {
            throw new InvalidRegistrationException(
                    "newPassword and confirmPassword must match.");
        }

        if (request.newPassword()
                .getBytes(StandardCharsets.UTF_8).length > 72) {

            throw new InvalidRegistrationException(
                    "newPassword must be at most 72 UTF-8 bytes.");
        }

        if (passwordEncoder.matches(
                request.newPassword(),
                account.passwordHash())) {

            throw new InvalidRegistrationException(
                    "newPassword must differ from currentPassword.");
        }

        if (!userRepository.updatePassword(
                userId,
                passwordEncoder.encode(request.newPassword()))) {

            throw new InvalidCredentialsException();
        }
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
