package com.vidyasetu.auth.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import com.vidyasetu.auth.controller.AuthController;
import com.vidyasetu.auth.dto.RegisterRequest;
import com.vidyasetu.auth.dto.SignupVerificationRequest;
import com.vidyasetu.auth.model.UserRole;
import com.vidyasetu.auth.repository.PendingRegistrationRepository;
import com.vidyasetu.auth.repository.PasswordResetTokenRepository;
import com.vidyasetu.auth.repository.RefreshTokenRevocationRepository;
import com.vidyasetu.auth.repository.UserRepository;

class SignupVerificationTests {
	private final UserRepository users = mock(UserRepository.class);
	private final PendingRegistrationRepository pending = mock(PendingRegistrationRepository.class);
	private final ResendEmailService email = mock(ResendEmailService.class);
	private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);
	private final AuthService service = new AuthService(
			users,
			pending,
			encoder,
			mock(JwtService.class),
			mock(RefreshTokenRevocationRepository.class),
			mock(PasswordResetTokenRepository.class),
			email,
			Runnable::run);

	@Test
	void signupCreatesAccountOnlyAfterEmailCodeIsVerified() {
		when(users.findByEmail("user@example.com")).thenReturn(Optional.empty());
		AuthController controller = new AuthController(service);

		var started = controller.register(new RegisterRequest(
				" User ", "USER@EXAMPLE.COM", "UserPass@123", "UserPass@123", UserRole.STUDENT), null);

		assertEquals(202, started.getStatusCode().value());
		assertTrue(started.getBody().message().contains("verification code"));
		ArgumentCaptor<String> codeCaptor = ArgumentCaptor.forClass(String.class);
		ArgumentCaptor<String> codeHashCaptor = ArgumentCaptor.forClass(String.class);
		ArgumentCaptor<String> passwordHashCaptor = ArgumentCaptor.forClass(String.class);
		verify(email).sendSignupVerificationCode(eq("user@example.com"), codeCaptor.capture());
		verify(pending).save(anyString(), eq("User"), eq("user@example.com"), passwordHashCaptor.capture(),
				eq(UserRole.STUDENT), codeHashCaptor.capture(), anyLong());
		verify(users, never()).insert(org.mockito.ArgumentMatchers.any());

		String code = codeCaptor.getValue();
		assertTrue(code.matches("\\d{6}"));
		assertNotEquals(code, codeHashCaptor.getValue());
		assertTrue(encoder.matches("UserPass@123", passwordHashCaptor.getValue()));

		when(pending.findCodeHash(eq("user@example.com"), anyLong(), eq(5)))
				.thenReturn(Optional.of(codeHashCaptor.getValue()));
		when(pending.createAccountAndConsume(eq("user@example.com"), eq(codeHashCaptor.getValue()),
				anyLong(), eq(5))).thenReturn(true);
		var verified = controller.verifyRegistration(new SignupVerificationRequest("USER@EXAMPLE.COM", code));

		assertEquals("Account created successfully.", verified.message());
		verify(pending).createAccountAndConsume(eq("user@example.com"), eq(codeHashCaptor.getValue()),
				anyLong(), eq(5));
	}

	@Test
	void existingEmailDoesNotReceiveAnotherSignupCode() {
		when(users.findByEmail("user@example.com")).thenReturn(Optional.of(
				new com.vidyasetu.auth.model.UserAccount(
						"user-id", "User", "user@example.com", "password-hash", UserRole.STUDENT)));

		service.beginRegistration(new RegisterRequest(
				"User", "user@example.com", "UserPass@123", "UserPass@123", UserRole.STUDENT));

		verifyNoInteractions(pending, email);
	}

	@Test
	void invalidVerificationCodeDoesNotCreateAccount() {
		when(pending.findCodeHash(eq("user@example.com"), anyLong(), eq(5)))
				.thenReturn(Optional.of(encoder.encode("111111")));

		assertThrows(
				AuthExceptions.InvalidRegistrationException.class,
				() -> service.verifyRegistration(new SignupVerificationRequest("user@example.com", "000000")));
		verify(pending).recordInvalidAttempt(eq("user@example.com"), anyLong(), eq(5));
		verify(pending, never()).createAccountAndConsume(anyString(), anyString(), anyLong(), eq(5));
	}
}
