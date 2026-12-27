package com.vidyasetu.auth.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Optional;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.vidyasetu.auth.controller.AuthController;
import com.vidyasetu.auth.controller.AuthExceptionHandler;
import com.vidyasetu.auth.dto.ForgotPasswordRequest;
import com.vidyasetu.auth.dto.ResetPasswordWithTokenRequest;
import com.vidyasetu.auth.model.UserAccount;
import com.vidyasetu.auth.model.UserRole;
import com.vidyasetu.auth.repository.PendingRegistrationRepository;
import com.vidyasetu.auth.repository.PasswordResetTokenRepository;
import com.vidyasetu.auth.repository.RefreshTokenRevocationRepository;
import com.vidyasetu.auth.repository.UserRepository;
import com.vidyasetu.auth.service.AuthExceptions.InvalidRegistrationException;
import com.vidyasetu.auth.service.ResendEmailService.EmailDeliveryException;

class PasswordResetTests {
	private final UserRepository users = mock(UserRepository.class);
	private final PasswordResetTokenRepository tokens = mock(PasswordResetTokenRepository.class);
	private final ResendEmailService email = mock(ResendEmailService.class);
	private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);
	private final AuthService service = new AuthService(users, mock(PendingRegistrationRepository.class),
			encoder, mock(JwtService.class),
			mock(RefreshTokenRevocationRepository.class), tokens, email, Runnable::run);
	private final UserAccount account = new UserAccount(
			"user-id", "User", "user@example.com", encoder.encode("OldPassword1"), UserRole.STUDENT);

	@Test
	void forgotPasswordHashesTokenForRegisteredAccount() throws Exception {
		when(users.findByEmail("user@example.com")).thenReturn(Optional.of(account));
		AuthController controller = new AuthController(service);

		var existing = controller.forgotPassword(new ForgotPasswordRequest("USER@EXAMPLE.COM"));

		ArgumentCaptor<String> link = ArgumentCaptor.forClass(String.class);
		ArgumentCaptor<String> storedHash = ArgumentCaptor.forClass(String.class);
		verify(email).sendPasswordResetEmail(org.mockito.ArgumentMatchers.eq(account.email()), link.capture());
		verify(tokens).insert(anyString(), org.mockito.ArgumentMatchers.eq(account.id()),
				storedHash.capture(), anyLong());
		String token = link.getValue().substring(link.getValue().indexOf("?token=") + 7);
		String expectedHash = HexFormat.of().formatHex(
				MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
		assertEquals(expectedHash, storedHash.getValue());
		assertFalse(storedHash.getValue().equals(token));
		assertEquals(200, existing.getStatusCode().value());
	}

	@Test
	void deliveryFailureDoesNotChangeAcceptedResponse() {
		when(users.findByEmail(account.email())).thenReturn(Optional.of(account));
		doThrow(new EmailDeliveryException("test")).when(email).sendPasswordResetEmail(anyString(), anyString());

		assertEquals(200, new AuthController(service)
				.forgotPassword(new ForgotPasswordRequest(account.email())).getStatusCode().value());
	}

	@Test
	void forgotPasswordQueuesBothAddressesBeforeLookingUpAccounts() {
		List<Runnable> queued = new ArrayList<>();
		AuthService asynchronous = new AuthService(users, mock(PendingRegistrationRepository.class),
				encoder, mock(JwtService.class),
				mock(RefreshTokenRevocationRepository.class), tokens, email, queued::add);
		when(users.findByEmail("user@example.com")).thenReturn(Optional.of(account));
		when(users.findByEmail("missing@example.com")).thenReturn(Optional.empty());

		asynchronous.forgotPassword(new ForgotPasswordRequest("user@example.com"));
		asynchronous.forgotPassword(new ForgotPasswordRequest("missing@example.com"));

		assertEquals(2, queued.size());
		verifyNoInteractions(users, tokens, email);
		queued.get(1).run();
		verify(users).findByEmail("missing@example.com");
		verifyNoInteractions(tokens, email);
	}

	@Test
	void forgotPasswordReturnsSameResponseForKnownAndUnknownEmail() throws Exception {
		when(users.findByEmail("missing@example.com")).thenReturn(Optional.empty());
		when(users.findByEmail("user@example.com")).thenReturn(Optional.of(account));
		var mvc = MockMvcBuilders.standaloneSetup(new AuthController(service))
				.setControllerAdvice(new AuthExceptionHandler()).build();

		var missing = mvc.perform(post("/api/v1/auth/forgot-password")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"email\":\"missing@example.com\"}"))
				.andExpect(status().isOk())
				.andReturn();
		verifyNoInteractions(tokens, email);
		var existing = mvc.perform(post("/api/v1/auth/forgot-password")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"email\":\"user@example.com\"}"))
				.andExpect(status().isOk())
				.andReturn();
		assertEquals(existing.getResponse().getContentAsString(), missing.getResponse().getContentAsString());
	}

	@Test
	void resetUsesAtomicConsumptionAndRejectsReuseOrExpiry() {
		when(tokens.findUserIdByTokenHash(anyString(), anyLong()))
				.thenReturn(Optional.of(account.id()), Optional.empty());
		when(users.findById(account.id())).thenReturn(Optional.of(account));
		when(tokens.updatePasswordAndConsumeToken(anyString(), anyString(), anyLong(), anyString()))
				.thenReturn(true);
		ResetPasswordWithTokenRequest request =
				new ResetPasswordWithTokenRequest("random-token", "NewPassword1", "NewPassword1");

		service.resetPasswordWithToken(request);

		ArgumentCaptor<String> passwordHash = ArgumentCaptor.forClass(String.class);
		verify(tokens).updatePasswordAndConsumeToken(
				org.mockito.ArgumentMatchers.eq(account.id()), anyString(), anyLong(), passwordHash.capture());
		assertTrue(encoder.matches("NewPassword1", passwordHash.getValue()));
		assertThrows(InvalidRegistrationException.class, () -> service.resetPasswordWithToken(request));
	}

	@Test
	void failedAtomicConsumptionAndInvalidPasswordsAreRejected() {
		when(tokens.findUserIdByTokenHash(anyString(), anyLong())).thenReturn(Optional.of(account.id()));
		when(users.findById(account.id())).thenReturn(Optional.of(account));
		when(tokens.updatePasswordAndConsumeToken(anyString(), anyString(), anyLong(), anyString()))
				.thenReturn(false);

		assertThrows(InvalidRegistrationException.class, () -> service.resetPasswordWithToken(
				new ResetPasswordWithTokenRequest("token", "NewPassword1", "mismatch")));
		assertThrows(InvalidRegistrationException.class, () -> service.resetPasswordWithToken(
				new ResetPasswordWithTokenRequest("token", "OldPassword1", "OldPassword1")));
		verify(tokens, never()).updatePasswordAndConsumeToken(anyString(), anyString(), anyLong(), anyString());
		assertThrows(InvalidRegistrationException.class, () -> service.resetPasswordWithToken(
				new ResetPasswordWithTokenRequest("token", "NewPassword1", "NewPassword1")));
	}
}
