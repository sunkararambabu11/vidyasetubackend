package com.vidyasetu.auth.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import com.vidyasetu.auth.controller.AuthController;
import com.vidyasetu.auth.dto.AdminPasswordChangeRequest;
import com.vidyasetu.auth.dto.LoginRequest;
import com.vidyasetu.auth.dto.PasswordResetRequest;
import com.vidyasetu.auth.dto.PublicPasswordResetRequest;
import com.vidyasetu.auth.dto.RefreshTokenRequest;
import com.vidyasetu.auth.dto.RegisterRequest;
import com.vidyasetu.auth.model.UserAccount;
import com.vidyasetu.auth.model.UserRole;
import com.vidyasetu.auth.repository.PendingRegistrationRepository;
import com.vidyasetu.auth.repository.RefreshTokenRevocationRepository;
import com.vidyasetu.auth.repository.PasswordResetTokenRepository;
import com.vidyasetu.auth.repository.UserRepository;
import com.vidyasetu.auth.service.AuthExceptions.InvalidCredentialsException;
import com.vidyasetu.auth.service.AuthExceptions.InvalidRefreshTokenException;
import com.vidyasetu.auth.service.AuthExceptions.InvalidRegistrationException;

class AuthServiceTests {
	private static final String JWT_SECRET = Base64.getEncoder().encodeToString(new byte[64]);
	private final InMemoryUserRepository repository = new InMemoryUserRepository();
	private final InMemoryRefreshTokenRevocationRepository revocations =
			new InMemoryRefreshTokenRevocationRepository();
	private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);
	private final JwtService jwtService = new JwtService(JWT_SECRET, 3600, 2592000);
	private final AuthService authService = new AuthService(repository, mock(PendingRegistrationRepository.class),
			passwordEncoder, jwtService, revocations,
			mock(PasswordResetTokenRepository.class), mock(ResendEmailService.class), Runnable::run);

	@Test
	void registerRejectsPasswordConfirmationMismatch() {
		RegisterRequest request = new RegisterRequest(
				"Ravi Kumar", "ravi@gmail.com", "Ravi@12345", "different", UserRole.STUDENT);

		assertThrows(InvalidRegistrationException.class, () -> authService.beginRegistration(request));
		assertTrue(repository.users.isEmpty());
	}

	@Test
	void registerRejectsAdminRole() {
		RegisterRequest request = new RegisterRequest(
				"Ravi Kumar", "ravi@gmail.com", "Ravi@12345", "Ravi@12345", UserRole.ADMIN);

		assertThrows(InvalidRegistrationException.class, () -> authService.beginRegistration(request));
		assertTrue(repository.users.isEmpty());
	}

	@Test
	void publicRegistrationDoesNotRevealDuplicateEmails() {
		AuthController controller = new AuthController(authService);
		RegisterRequest request = new RegisterRequest(
				"Ravi Kumar", "ravi@gmail.com", "Ravi@12345", "Ravi@12345", UserRole.STUDENT);

		var successfulResponse = controller.register(request, null);
		createUser(request);
		var duplicateResponse = controller.register(request, null);

		assertEquals(successfulResponse.getStatusCode(), duplicateResponse.getStatusCode());
		assertEquals(202, successfulResponse.getStatusCode().value());
		assertEquals(successfulResponse.getBody(), duplicateResponse.getBody());
	}

	@Test
	void loginReturnsJwtAndRejectsIncorrectPassword() {
		createUser(new RegisterRequest(
				"Ravi Kumar", "ravi@gmail.com", "Ravi@12345", "Ravi@12345", UserRole.TEACHER));

		var loginResponse = authService.login(new LoginRequest("ravi@gmail.com", "Ravi@12345"));
		assertEquals("Bearer", loginResponse.tokenType());
		assertEquals("TEACHER", jwtService.parseToken(loginResponse.accessToken()).get("role", String.class));
		assertFalse(jwtService.parseToken(loginResponse.accessToken()).containsKey("email"));
		assertEquals("ravi@gmail.com", loginResponse.user().email());

		assertThrows(InvalidCredentialsException.class,
				() -> authService.login(new LoginRequest("ravi@gmail.com", "wrong-password")));
	}

	@Test
	void loginSupportsTrustedAdminAccount() {
		repository.insert(new UserAccount(
				"admin-id",
				"Admin User",
				"admin@example.com",
				passwordEncoder.encode("AdminPass@123"),
				UserRole.ADMIN));

		var loginResponse = authService.login(new LoginRequest("admin@example.com", "AdminPass@123"));

		assertEquals(UserRole.ADMIN, loginResponse.user().role());
		assertEquals("ADMIN", jwtService.parseToken(loginResponse.accessToken()).get("role", String.class));
	}

	@Test
	void refreshIssuesNewTokensAndRejectsAccessTokens() {
		createUser(new RegisterRequest(
				"Ravi Kumar", "ravi@gmail.com", "Ravi@12345", "Ravi@12345", UserRole.STUDENT));
		var loginResponse = authService.login(new LoginRequest("ravi@gmail.com", "Ravi@12345"));

		var refreshed = authService.refresh(new RefreshTokenRequest(loginResponse.refreshToken()));

		assertEquals("ravi@gmail.com", refreshed.user().email());
		assertEquals(loginResponse.refreshToken(), refreshed.refreshToken());
		assertFalse(jwtService.parseToken(refreshed.accessToken()).containsKey("email"));
		assertThrows(InvalidRefreshTokenException.class,
				() -> authService.refresh(new RefreshTokenRequest(loginResponse.accessToken())));
	}

	@Test
	void logoutRevokesRefreshTokenAndIsIdempotent() {
		createUser(new RegisterRequest(
				"Ravi Kumar", "ravi@gmail.com", "Ravi@12345", "Ravi@12345", UserRole.STUDENT));
		var loginResponse = authService.login(new LoginRequest("ravi@gmail.com", "Ravi@12345"));
		var request = new RefreshTokenRequest(loginResponse.refreshToken());

		authService.logout(request);
		authService.logout(request);

		assertThrows(InvalidRefreshTokenException.class, () -> authService.refresh(request));
	}

	@Test
	void logoutRejectsAccessTokens() {
		createUser(new RegisterRequest(
				"Ravi Kumar", "ravi@gmail.com", "Ravi@12345", "Ravi@12345", UserRole.STUDENT));
		var loginResponse = authService.login(new LoginRequest("ravi@gmail.com", "Ravi@12345"));

		assertThrows(InvalidRefreshTokenException.class,
				() -> authService.logout(new RefreshTokenRequest(loginResponse.accessToken())));
	}

	@Test
	void profileReturnsAccountAndResetPasswordChangesCredential() {
		var user = createUser(new RegisterRequest(
				"Ravi Kumar", "ravi@gmail.com", "Ravi@12345", "Ravi@12345", UserRole.STUDENT));

		assertEquals(user, authService.profile(user.id()));
		authService.resetPassword(user.id(),
				new PasswordResetRequest("Ravi@12345", "NewPass@123", "NewPass@123"));

		assertEquals(user.email(), authService.login(new LoginRequest("ravi@gmail.com", "NewPass@123")).user().email());
		assertThrows(InvalidCredentialsException.class,
				() -> authService.login(new LoginRequest("ravi@gmail.com", "Ravi@12345")));
	}

	@Test
	void passwordChangesInvalidateOldRefreshTokensAndAllowNewSessions() {
		var user = createUser(new RegisterRequest(
				"Ravi Kumar", "ravi@gmail.com", "Ravi@12345", "Ravi@12345", UserRole.STUDENT));
		var old = authService.login(new LoginRequest(user.email(), "Ravi@12345"));
		authService.resetPassword(user.id(),
				new PasswordResetRequest("Ravi@12345", "NewPass@123", "NewPass@123"));

		assertThrows(InvalidRefreshTokenException.class,
				() -> authService.refresh(new RefreshTokenRequest(old.refreshToken())));
		var current = authService.login(new LoginRequest(user.email(), "NewPass@123"));
		assertEquals(user.email(), authService.refresh(new RefreshTokenRequest(current.refreshToken())).user().email());
	}

	@Test
	void adminPasswordChangeInvalidatesOldRefreshTokens() {
		var user = createUser(new RegisterRequest(
				"Ravi Kumar", "ravi@gmail.com", "Ravi@12345", "Ravi@12345", UserRole.STUDENT));
		var old = authService.login(new LoginRequest(user.email(), "Ravi@12345"));
		authService.changePasswordByAdmin(new AdminPasswordChangeRequest(
				null, user.id(), null, "NewPass@123", "NewPass@123"));

		assertThrows(InvalidRefreshTokenException.class,
				() -> authService.refresh(new RefreshTokenRequest(old.refreshToken())));
	}

	@Test
	void resetPasswordRequiresCurrentPasswordAndMatchingConfirmation() {
		var user = createUser(new RegisterRequest(
				"Ravi Kumar", "ravi@gmail.com", "Ravi@12345", "Ravi@12345", UserRole.STUDENT));

		assertThrows(InvalidCredentialsException.class, () -> authService.resetPassword(user.id(),
				new PasswordResetRequest("wrong-password", "NewPass@123", "NewPass@123")));
		assertThrows(InvalidRegistrationException.class, () -> authService.resetPassword(user.id(),
				new PasswordResetRequest("Ravi@12345", "NewPass@123", "mismatch")));
		assertTrue(passwordEncoder.matches("Ravi@12345",
				repository.findByEmail(user.email()).orElseThrow().passwordHash()));
	}

	@Test
	void publicResetPasswordByEmailChangesCredentialBeforeLogin() {
		createUser(new RegisterRequest(
				"Ravi Kumar", "ravi@gmail.com", "Ravi@12345", "Ravi@12345", UserRole.STUDENT));

		authService.resetPasswordByEmail(new PublicPasswordResetRequest(
				"RAVI@GMAIL.COM", "NewPass@123", "NewPass@123"));

		assertTrue(passwordEncoder.matches(
				"NewPass@123",
				repository.findByEmail("ravi@gmail.com").orElseThrow().passwordHash()));
		assertThrows(InvalidCredentialsException.class,
				() -> authService.login(new LoginRequest("ravi@gmail.com", "Ravi@12345")));
		assertEquals("ravi@gmail.com",
				authService.login(new LoginRequest("ravi@gmail.com", "NewPass@123")).user().email());
	}

	@Test
	void publicResetPasswordValidatesConfirmationAndSamePassword() {
		var user = createUser(new RegisterRequest(
				"Ravi Kumar", "ravi@gmail.com", "Ravi@12345", "Ravi@12345", UserRole.STUDENT));

		assertThrows(InvalidRegistrationException.class,
				() -> authService.resetPasswordByEmail(new PublicPasswordResetRequest(
						user.email(), "NewPass@123", "different")));
		assertThrows(InvalidRegistrationException.class,
				() -> authService.resetPasswordByEmail(new PublicPasswordResetRequest(
						user.email(), "Ravi@12345", "Ravi@12345")));
	}

	@Test
	void adminCanChangePasswordByEmailUserIdOrProfileIdIncludingAdminAccounts() {
		repository.insert(new UserAccount(
				"admin-id",
				"Admin User",
				"admin@example.com",
				passwordEncoder.encode("AdminPass@123"),
				UserRole.ADMIN));
		authService.changePasswordByAdmin(new AdminPasswordChangeRequest(
				"ADMIN@EXAMPLE.COM", null, null, "AdminNew@123", "AdminNew@123"));
		assertTrue(passwordEncoder.matches(
				"AdminNew@123", repository.findById("admin-id").orElseThrow().passwordHash()));

		var student = createUser(new RegisterRequest(
				"Ravi Kumar", "ravi@gmail.com", "Ravi@12345", "Ravi@12345", UserRole.STUDENT));
		authService.changePasswordByAdmin(new AdminPasswordChangeRequest(
				null, student.id(), null, "UserNew@123", "UserNew@123"));
		assertTrue(passwordEncoder.matches(
				"UserNew@123", repository.findById(student.id()).orElseThrow().passwordHash()));

		repository.profileOwners.put("teacher-profile-id", student.id());
		authService.changePasswordByAdmin(new AdminPasswordChangeRequest(
				null, null, "teacher-profile-id", "ProfileNew@123", "ProfileNew@123"));
		assertTrue(passwordEncoder.matches(
				"ProfileNew@123", repository.findById(student.id()).orElseThrow().passwordHash()));
	}

	@Test
	void adminPasswordChangeRequiresOneIdentifierAndMatchingConfirmation() {
		assertThrows(InvalidRegistrationException.class, () -> authService.changePasswordByAdmin(
				new AdminPasswordChangeRequest(null, null, null, "NewPass@123", "NewPass@123")));
		assertThrows(InvalidRegistrationException.class, () -> authService.changePasswordByAdmin(
				new AdminPasswordChangeRequest(
						"ravi@gmail.com", "student-id", null, "NewPass@123", "different")));
	}

	private UserAccount createUser(RegisterRequest request) {
		UserAccount account = new UserAccount(
				UUID.randomUUID().toString(),
				request.fullName().trim(),
				request.email().trim().toLowerCase(Locale.ROOT),
				passwordEncoder.encode(request.password()),
				request.role());
		assertTrue(repository.insert(account));
		return account;
	}

	private static class InMemoryUserRepository implements UserRepository {
		private final Map<String, UserAccount> users = new HashMap<>();
		private final Map<String, String> profileOwners = new HashMap<>();

		@Override
		public Optional<UserAccount> findByEmail(String email) {
			return Optional.ofNullable(users.get(email));
		}

		@Override
		public Optional<UserAccount> findById(String id) {
			return users.values().stream().filter(user -> user.id().equals(id)).findFirst();
		}

		@Override
		public Optional<UserAccount> findByProfileId(String profileId) {
			return Optional.ofNullable(profileOwners.get(profileId)).flatMap(this::findById);
		}

		@Override
		public boolean insert(UserAccount user) {
			if (users.containsKey(user.email())) {
				return false;
			}
			users.put(user.email(), user);
			return true;
		}

		@Override
		public boolean updatePassword(String id, String passwordHash) {
			Optional<UserAccount> existing = findById(id);
			if (existing.isEmpty()) {
				return false;
			}
			UserAccount user = existing.get();
			users.put(user.email(), new UserAccount(
					user.id(), user.fullName(), user.email(), passwordHash, user.role(), user.sessionVersion() + 1));
			return true;
		}
	}

	private static class InMemoryRefreshTokenRevocationRepository implements RefreshTokenRevocationRepository {
		private final Set<String> revokedTokenHashes = new HashSet<>();

		@Override
		public boolean isRevoked(String tokenHash) {
			return revokedTokenHashes.contains(tokenHash);
		}

		@Override
		public void revoke(String tokenHash, long expiresAtEpochSecond) {
			revokedTokenHashes.add(tokenHash);
		}
	}
}
