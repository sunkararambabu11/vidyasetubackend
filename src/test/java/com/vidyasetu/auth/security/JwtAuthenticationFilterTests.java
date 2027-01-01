package com.vidyasetu.auth.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Base64;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

import com.vidyasetu.auth.model.UserAccount;
import com.vidyasetu.auth.model.UserRole;
import com.vidyasetu.auth.repository.UserRepository;
import com.vidyasetu.auth.service.JwtService;

import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;

class JwtAuthenticationFilterTests {
	private static final String JWT_SECRET = Base64.getEncoder().encodeToString(new byte[64]);
	private final JwtService jwtService = new JwtService(JWT_SECRET, 3600, 2592000);
	private final UserRepository users = mock(UserRepository.class);
	private final JwtAuthenticationFilter filter = new JwtAuthenticationFilter(jwtService, users);

	@AfterEach
	void clearSecurityContext() {
		SecurityContextHolder.clearContext();
	}

	@Test
	void passwordChangeInvalidatesAccessTokenAndNewTokenWorks() throws Exception {
		UserAccount before = new UserAccount("id", "User", "user@example.com", "old", UserRole.STUDENT, 0);
		UserAccount after = new UserAccount("id", "User", "user@example.com", "new", UserRole.STUDENT, 1);
		String oldToken = jwtService.issueToken(before);
		AtomicInteger passedToChain = new AtomicInteger();
		when(users.findById("id")).thenReturn(Optional.of(before), Optional.of(after), Optional.of(after));

		assertEquals(200, request(oldToken, passedToChain).getStatus());
		SecurityContextHolder.clearContext();
		assertEquals(401, request(oldToken, passedToChain).getStatus());
		assertEquals(200, request(jwtService.issueToken(after), passedToChain).getStatus());
		assertEquals(2, passedToChain.get());
	}

	@Test
	void tokensWithoutSessionVersionAreRejected() {
		Claims legacyClaims = mock(Claims.class);
		UserAccount user = new UserAccount("id", "User", "user@example.com", "old", UserRole.STUDENT);
		assertFalse(jwtService.hasCurrentSessionVersion(legacyClaims, user));
	}

	private MockHttpServletResponse request(String token, AtomicInteger passedToChain) throws Exception {
		MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/student/profile");
		request.setServletPath("/api/v1/student/profile");
		request.addHeader("Authorization", "Bearer " + token);
		MockHttpServletResponse response = new MockHttpServletResponse();
		FilterChain chain = (filteredRequest, filteredResponse) -> passedToChain.incrementAndGet();
		filter.doFilter(request, response, chain);
		return response;
	}
}
