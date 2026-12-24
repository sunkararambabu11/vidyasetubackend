package com.vidyasetu.auth.repository;

import java.util.Optional;

public interface PasswordResetTokenRepository {
	void insert(String id, String userId, String tokenHash, long expiresAtEpochSeconds);

	Optional<String> findUserIdByTokenHash(String tokenHash, long nowEpochSeconds);

	boolean updatePasswordAndConsumeToken(
			String userId, String tokenHash, long nowEpochSeconds, String passwordHash);
}
