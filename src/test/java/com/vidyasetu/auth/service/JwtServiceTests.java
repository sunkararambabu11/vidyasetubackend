package com.vidyasetu.auth.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Base64;

import org.junit.jupiter.api.Test;

import com.vidyasetu.auth.model.UserAccount;
import com.vidyasetu.auth.model.UserRole;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

class JwtServiceTests {
	private final UserAccount user = new UserAccount("id", "User", "user@example.com", "unused", UserRole.STUDENT);

	@Test
	void accessAndRefreshTokensUseHs512AndCanBeVerified() {
		for (int keyLength : new int[] {64, 96}) {
			byte[] key = new byte[keyLength];
			JwtService service = new JwtService(Base64.getEncoder().encodeToString(key), 3600, 2592000);
			for (String token : new String[] {service.issueToken(user), service.issueRefreshToken(user)}) {
				var parsed = Jwts.parser().verifyWith(Keys.hmacShaKeyFor(key)).build().parseSignedClaims(token);
				assertEquals("HS512", parsed.getHeader().getAlgorithm());
				assertEquals(user.id(), service.parseToken(token).getSubject());
			}
			assertEquals(user.id(), service.parseRefreshToken(service.issueRefreshToken(user)).getSubject());
		}
	}

	@Test
	void rejectsSecretsShorterThan64Bytes() {
		JwtService service = new JwtService(Base64.getEncoder().encodeToString(new byte[63]), 3600, 2592000);

		assertThrows(IllegalStateException.class, () -> service.issueToken(user));
		assertThrows(IllegalStateException.class, () -> service.issueRefreshToken(user));
	}
}
