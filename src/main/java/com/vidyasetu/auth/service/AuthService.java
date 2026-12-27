
package com.vidyasetu.auth.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Executor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;

import com.vidyasetu.auth.dto.AdminPasswordChangeRequest;
import com.vidyasetu.auth.dto.ForgotPasswordRequest;
import com.vidyasetu.auth.dto.LoginRequest;
import com.vidyasetu.auth.dto.LoginResponse;
import com.vidyasetu.auth.dto.PasswordResetRequest;
import com.vidyasetu.auth.dto.PublicPasswordResetRequest;
import com.vidyasetu.auth.dto.RefreshTokenRequest;
import com.vidyasetu.auth.dto.RegisterRequest;
import com.vidyasetu.auth.dto.ResetPasswordWithTokenRequest;
import com.vidyasetu.auth.dto.SignupVerificationRequest;
import com.vidyasetu.auth.dto.UserResponse;
import com.vidyasetu.auth.model.UserAccount;
import com.vidyasetu.auth.model.UserRole;
import com.vidyasetu.auth.repository.PendingRegistrationRepository;
import com.vidyasetu.auth.repository.RefreshTokenRevocationRepository;
import com.vidyasetu.auth.repository.PasswordResetTokenRepository;
import com.vidyasetu.auth.repository.UserRepository;
import com.vidyasetu.auth.service.AuthExceptions.AccountNotFoundException;
import com.vidyasetu.auth.service.AuthExceptions.DuplicateEmailException;
import com.vidyasetu.auth.service.AuthExceptions.InvalidCredentialsException;
import com.vidyasetu.auth.service.AuthExceptions.InvalidRefreshTokenException;
import com.vidyasetu.auth.service.AuthExceptions.InvalidRegistrationException;
import com.vidyasetu.auth.service.ResendEmailService.EmailDeliveryException;
import com.vidyasetu.cloudflare.D1ApiException;

@Service
public class AuthService {
    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final long RESET_TOKEN_LIFETIME_SECONDS = 300;
    private static final long SIGNUP_CODE_LIFETIME_SECONDS = 300;
    private static final int SIGNUP_CODE_MAX_ATTEMPTS = 5;

    private final UserRepository userRepository;
    private final PendingRegistrationRepository pendingRegistrationRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final RefreshTokenRevocationRepository refreshTokenRevocationRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final ResendEmailService resendEmailService;
    private final Executor passwordResetExecutor;

    public AuthService(
            UserRepository userRepository,
            PendingRegistrationRepository pendingRegistrationRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            RefreshTokenRevocationRepository refreshTokenRevocationRepository,
            PasswordResetTokenRepository passwordResetTokenRepository,
            ResendEmailService resendEmailService,
            @Qualifier("passwordResetExecutor") Executor passwordResetExecutor) {

        this.userRepository = userRepository;
        this.pendingRegistrationRepository = pendingRegistrationRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.refreshTokenRevocationRepository = refreshTokenRevocationRepository;
        this.passwordResetTokenRepository = passwordResetTokenRepository;
        this.resendEmailService = resendEmailService;
        this.passwordResetExecutor = passwordResetExecutor;
    }

    public void beginRegistration(RegisterRequest request) {
        if (request.role() == UserRole.ADMIN) {
            throw new InvalidRegistrationException(
                    "ADMIN registration requires administrator authorization.");
        }

        validatePassword(request.password(), request.confirmPassword());
        String email = normalizeEmail(request.email());
        if (userRepository.findByEmail(email).isPresent()) {
            return;
        }

        String code = String.format(Locale.ROOT, "%06d", SECURE_RANDOM.nextInt(1_000_000));
        pendingRegistrationRepository.save(
                UUID.randomUUID().toString(),
                request.fullName().trim(),
                email,
                passwordEncoder.encode(request.password()),
                request.role(),
                passwordEncoder.encode(code),
                Instant.now().getEpochSecond() + SIGNUP_CODE_LIFETIME_SECONDS);
        resendEmailService.sendSignupVerificationCode(email, code);
    }

    public void verifyRegistration(SignupVerificationRequest request) {
        String email = normalizeEmail(request.email());
        long now = Instant.now().getEpochSecond();
        Optional<String> codeHash = pendingRegistrationRepository.findCodeHash(
                email, now, SIGNUP_CODE_MAX_ATTEMPTS);
        if (codeHash.isEmpty()) {
            throw new InvalidRegistrationException("Verification code is invalid or expired.");
        }
        if (!passwordEncoder.matches(request.code(), codeHash.get())) {
            pendingRegistrationRepository.recordInvalidAttempt(
                    email, now, SIGNUP_CODE_MAX_ATTEMPTS);
            throw new InvalidRegistrationException("Verification code is invalid or expired.");
        }
        if (!pendingRegistrationRepository.createAccountAndConsume(
                email,
                codeHash.get(),
                now,
                SIGNUP_CODE_MAX_ATTEMPTS)) {
            throw new InvalidRegistrationException("Verification code is invalid or expired.");
        }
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

        validatePasswordLength(password);
    }

    private void validatePasswordLength(String password) {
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
            var claims = jwtService.parseRefreshToken(request.refreshToken());
            if (refreshTokenRevocationRepository.isRevoked(tokenHash(request.refreshToken()))) {
                throw new InvalidRefreshTokenException();
            }

            account = userRepository.findById(claims.getSubject())
                    .orElseThrow(InvalidRefreshTokenException::new);
            if (!jwtService.hasCurrentSessionVersion(claims, account)) {
                throw new InvalidRefreshTokenException();
            }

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

    public void logout(RefreshTokenRequest request) {
        try {
            var claims = jwtService.parseRefreshToken(request.refreshToken());
            refreshTokenRevocationRepository.revoke(
                    tokenHash(request.refreshToken()),
                    claims.getExpiration().toInstant().getEpochSecond());
        } catch (io.jsonwebtoken.JwtException | IllegalArgumentException exception) {
            throw new InvalidRefreshTokenException();
        }
    }

    public void forgotPassword(ForgotPasswordRequest request) {
        String email = normalizeEmail(request.email());
        passwordResetExecutor.execute(() -> {
            try {
                userRepository.findByEmail(email).ifPresent(account -> {
                    byte[] tokenBytes = new byte[32];
                    SECURE_RANDOM.nextBytes(tokenBytes);
                    String token = Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);
                    passwordResetTokenRepository.insert(
                            UUID.randomUUID().toString(), account.id(), tokenHash(token),
                            Instant.now().getEpochSecond() + RESET_TOKEN_LIFETIME_SECONDS);
                    resendEmailService.sendPasswordResetEmail(account.email(),
                            "https://edvancedacademics.com/reset-password?token=" + token);
                });
            } catch (D1ApiException | RestClientException | EmailDeliveryException exception) {
                String reason = exception instanceof EmailDeliveryException
                        ? exception.getMessage() : exception.getClass().getSimpleName();
                log.error("Password reset request could not be completed: {}", reason);
            }
        });
    }

    public void resetPasswordWithToken(ResetPasswordWithTokenRequest request) {
        if (!request.newPassword().equals(request.confirmPassword())) {
            throw new InvalidRegistrationException("newPassword and confirmPassword must match.");
        }
        validatePasswordLength(request.newPassword());
        String hash = tokenHash(request.token());
        String userId = passwordResetTokenRepository.findUserIdByTokenHash(hash, Instant.now().getEpochSecond())
                .orElseThrow(() -> new InvalidRegistrationException("Reset link is invalid or expired."));
        UserAccount account = userRepository.findById(userId)
                .orElseThrow(() -> new InvalidRegistrationException("Reset link is invalid or expired."));
        if (passwordEncoder.matches(request.newPassword(), account.passwordHash())) {
            throw new InvalidRegistrationException("newPassword must differ from the current password.");
        }
        String passwordHash = passwordEncoder.encode(request.newPassword());
        if (!passwordResetTokenRepository.updatePasswordAndConsumeToken(
                userId, hash, Instant.now().getEpochSecond(), passwordHash)) {
            throw new InvalidRegistrationException("Reset link is invalid or expired.");
        }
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

    public void resetPasswordByEmail(PublicPasswordResetRequest request) {
        if (!request.newPassword().equals(request.confirmPassword())) {
            throw new InvalidRegistrationException(
                    "newPassword and confirmPassword must match.");
        }

        validatePasswordLength(request.newPassword());

        UserAccount account = userRepository.findByEmail(normalizeEmail(request.email()))
                .orElseThrow(AccountNotFoundException::new);

        if (passwordEncoder.matches(request.newPassword(), account.passwordHash())) {
            throw new InvalidRegistrationException(
                    "newPassword must differ from the current password.");
        }

        if (!userRepository.updatePassword(
                account.id(),
                passwordEncoder.encode(request.newPassword()))) {
            throw new AccountNotFoundException();
        }
    }

    public void changePasswordByAdmin(AdminPasswordChangeRequest request) {
        if (!request.newPassword().equals(request.confirmPassword())) {
            throw new InvalidRegistrationException(
                    "newPassword and confirmPassword must match.");
        }
        validatePasswordLength(request.newPassword());

        int identifierCount = (hasText(request.email()) ? 1 : 0)
                + (hasText(request.userId()) ? 1 : 0)
                + (hasText(request.profileId()) ? 1 : 0);
        if (identifierCount != 1) {
            throw new InvalidRegistrationException(
                    "Provide exactly one of email, userId, or profileId.");
        }

        UserAccount account;
        if (hasText(request.email())) {
            account = userRepository.findByEmail(normalizeEmail(request.email()))
                    .orElseThrow(AccountNotFoundException::new);
        } else if (hasText(request.userId())) {
            account = userRepository.findById(request.userId().trim())
                    .orElseThrow(AccountNotFoundException::new);
        } else {
            account = userRepository.findByProfileId(request.profileId().trim())
                    .orElseThrow(AccountNotFoundException::new);
        }

        if (passwordEncoder.matches(request.newPassword(), account.passwordHash())) {
            throw new InvalidRegistrationException("newPassword must differ from the current password.");
        }

        if (!userRepository.updatePassword(
                account.id(),
                passwordEncoder.encode(request.newPassword()))) {
            throw new AccountNotFoundException();
        }
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private String tokenHash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available.", exception);
        }
    }
}
