package com.vidyasetu.auth.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Repository;

import com.vidyasetu.cloudflare.CloudflareD1Client;
import com.vidyasetu.cloudflare.D1ApiException;
import com.vidyasetu.cloudflare.D1BatchStatement;

import tools.jackson.databind.JsonNode;

@Repository
public class D1PasswordResetTokenRepository implements PasswordResetTokenRepository {
	private final CloudflareD1Client d1Client;

	public D1PasswordResetTokenRepository(CloudflareD1Client d1Client) {
		this.d1Client = d1Client;
	}

	@Override
	public void insert(String id, String userId, String tokenHash, long expiresAtEpochSeconds) {
		if (d1Client.changes(
				"INSERT INTO password_reset_tokens (id, user_id, token_hash, expires_at) VALUES (?, ?, ?, ?)",
				List.<Object>of(id, userId, tokenHash, expiresAtEpochSeconds)) != 1) {
			throw new D1ApiException("Password reset token could not be stored.");
		}
	}

	@Override
	public Optional<String> findUserIdByTokenHash(String tokenHash, long nowEpochSeconds) {
		return d1Client.queryRows(
				"SELECT user_id FROM password_reset_tokens"
						+ " WHERE token_hash = ? AND used = 0 AND expires_at > ? LIMIT 1",
				List.<Object>of(tokenHash, nowEpochSeconds))
				.stream().findFirst()
				.map(row -> {
					JsonNode userId = row.get("user_id");
					if (userId == null || !userId.isTextual()) {
						throw new D1ApiException("Password reset token has no user ID.");
					}
					return userId.asText();
				});
	}

	@Override
	public boolean updatePasswordAndConsumeToken(
			String userId, String tokenHash, long nowEpochSeconds, String passwordHash) {
		List<JsonNode> results = d1Client.batch(List.of(
				new D1BatchStatement(
						"UPDATE users SET password_hash = ?, session_version = session_version + 1"
								+ " WHERE id = ? AND EXISTS"
								+ " (SELECT 1 FROM password_reset_tokens"
								+ " WHERE token_hash = ? AND user_id = ? AND used = 0 AND expires_at > ?)",
						List.<Object>of(passwordHash, userId, tokenHash, userId, nowEpochSeconds)),
				new D1BatchStatement(
						"UPDATE password_reset_tokens SET used = 1"
								+ " WHERE token_hash = ? AND user_id = ? AND used = 0"
								+ " AND expires_at > ? AND changes() = 1",
						List.<Object>of(tokenHash, userId, nowEpochSeconds))));
		long passwordChanges = d1Client.batchChanges(results.get(0));
		long tokenChanges = d1Client.batchChanges(results.get(1));
		if (passwordChanges != tokenChanges || passwordChanges > 1 || passwordChanges < 0) {
			throw new D1ApiException("Password reset batch returned inconsistent results.");
		}
		return passwordChanges == 1;
	}
}
