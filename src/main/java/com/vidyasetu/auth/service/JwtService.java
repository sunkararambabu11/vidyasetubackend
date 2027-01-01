package com.vidyasetu.auth.service;

import java.time.Instant;
import java.util.Date;

import javax.crypto.SecretKey;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.vidyasetu.auth.model.UserAccount;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;

@Service
public class JwtService {
	private final String encodedSecret;
	private final long expirationSeconds;
	private final long refreshExpirationSeconds;

	public JwtService(
			@Value("${security.jwt.secret:}") String encodedSecret,
			@Value("${security.jwt.expiration-seconds:3600}") long expirationSeconds,
			@Value("${security.jwt.refresh-expiration-seconds:2592000}") long refreshExpirationSeconds) {
		this.encodedSecret = encodedSecret;
		this.expirationSeconds = expirationSeconds;
		this.refreshExpirationSeconds = refreshExpirationSeconds;
	}

	public String issueToken(UserAccount user) {
		Instant issuedAt = Instant.now();
		return Jwts.builder()
				.subject(user.id())
				.claim("role", user.role().name())
				.claim("session_version", user.sessionVersion())
				.issuedAt(Date.from(issuedAt))
				.expiration(Date.from(issuedAt.plusSeconds(expirationSeconds)))
				.signWith(signingKey(), Jwts.SIG.HS512)
				.compact();
	}

	public String issueRefreshToken(UserAccount user) {
		Instant issuedAt = Instant.now();
		return Jwts.builder()
				.subject(user.id())
				.claim("token_use", "refresh")
				.claim("session_version", user.sessionVersion())
				.issuedAt(Date.from(issuedAt))
				.expiration(Date.from(issuedAt.plusSeconds(refreshExpirationSeconds)))
				.signWith(signingKey(), Jwts.SIG.HS512)
				.compact();
	}

	public Claims parseToken(String token) {
		return Jwts.parser()
				.verifyWith(signingKey())
				.build()
				.parseSignedClaims(token)
				.getPayload();
	}

	public Claims parseRefreshToken(String token) {
		Claims claims = parseToken(token);
		if (!"refresh".equals(claims.get("token_use", String.class))) {
			throw new io.jsonwebtoken.JwtException("Token is not a refresh token.");
		}
		return claims;
	}

	public boolean hasCurrentSessionVersion(Claims claims, UserAccount user) {
		Object version = claims.get("session_version");
		return (version instanceof Integer || version instanceof Long)
				&& ((Number) version).longValue() == user.sessionVersion();
	}

	public long expirationSeconds() {
		return expirationSeconds;
	}

	private SecretKey signingKey() {
		if (encodedSecret.isBlank()) {
			throw new IllegalStateException("Set JWT_SECRET to a base64-encoded key of at least 64 bytes.");
		}
		byte[] keyBytes;
		try {
			keyBytes = Decoders.BASE64.decode(encodedSecret);
		} catch (RuntimeException exception) {
			throw new IllegalStateException("JWT_SECRET must be valid base64.", exception);
		}
		if (keyBytes.length < 64) {
			throw new IllegalStateException("JWT_SECRET must decode to at least 64 bytes.");
		}
		return Keys.hmacShaKeyFor(keyBytes);
	}
}
