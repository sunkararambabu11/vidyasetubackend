package com.vidyasetu.auth.repository;

import java.util.Optional;

import com.vidyasetu.auth.model.UserRole;

public interface PendingRegistrationRepository {
	void save(
			String id,
			String fullName,
			String email,
			String passwordHash,
			UserRole role,
			String codeHash,
			long expiresAtEpochSeconds);

	Optional<String> findCodeHash(String email, long nowEpochSeconds, int maxAttempts);

	void recordInvalidAttempt(String email, long nowEpochSeconds, int maxAttempts);

	boolean createAccountAndConsume(
			String email,
			String codeHash,
			long nowEpochSeconds,
			int maxAttempts);
}
