package com.vidyasetu.auth.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Repository;

import com.vidyasetu.auth.model.UserRole;
import com.vidyasetu.cloudflare.CloudflareD1Client;
import com.vidyasetu.cloudflare.D1ApiException;
import com.vidyasetu.cloudflare.D1BatchStatement;

import tools.jackson.databind.JsonNode;

@Repository
public class D1PendingRegistrationRepository implements PendingRegistrationRepository {
	private final CloudflareD1Client d1Client;

	public D1PendingRegistrationRepository(CloudflareD1Client d1Client) {
		this.d1Client = d1Client;
	}

	@Override
	public void save(
			String id,
			String fullName,
			String email,
			String passwordHash,
			UserRole role,
			String codeHash,
			long expiresAtEpochSeconds) {
		if (d1Client.changes(
				"INSERT INTO pending_registrations"
						+ " (id, full_name, email, password_hash, role, code_hash, expires_at, attempts)"
						+ " VALUES (?, ?, ?, ?, ?, ?, ?, 0)"
						+ " ON CONFLICT(email) DO UPDATE SET"
						+ " id = excluded.id, full_name = excluded.full_name,"
						+ " password_hash = excluded.password_hash, role = excluded.role,"
						+ " code_hash = excluded.code_hash, expires_at = excluded.expires_at, attempts = 0",
				List.<Object>of(id, fullName, email, passwordHash, role.name(), codeHash,
						expiresAtEpochSeconds)) != 1) {
			throw new D1ApiException("Pending registration could not be stored.");
		}
	}

	@Override
	public Optional<String> findCodeHash(String email, long nowEpochSeconds, int maxAttempts) {
		return d1Client.queryRows(
				"SELECT code_hash FROM pending_registrations"
						+ " WHERE email = ? AND expires_at > ? AND attempts < ? LIMIT 1",
				List.<Object>of(email, nowEpochSeconds, maxAttempts))
				.stream().findFirst()
				.map(row -> {
					JsonNode codeHash = row.get("code_hash");
					if (codeHash == null || !codeHash.isTextual()) {
						throw new D1ApiException("Pending registration has no verification code hash.");
					}
					return codeHash.asText();
				});
	}

	@Override
	public void recordInvalidAttempt(String email, long nowEpochSeconds, int maxAttempts) {
		d1Client.changes(
				"UPDATE pending_registrations SET attempts = attempts + 1"
						+ " WHERE email = ? AND expires_at > ? AND attempts < ?",
				List.<Object>of(email, nowEpochSeconds, maxAttempts));
	}

	@Override
	public boolean createAccountAndConsume(
			String email,
			String codeHash,
			long nowEpochSeconds,
			int maxAttempts) {
		List<JsonNode> results = d1Client.batch(List.of(
				new D1BatchStatement(
						"INSERT INTO users (id, full_name, email, password_hash, role)"
								+ " SELECT id, full_name, email, password_hash, role"
								+ " FROM pending_registrations"
								+ " WHERE email = ? AND code_hash = ? AND expires_at > ? AND attempts < ?"
								+ " AND NOT EXISTS (SELECT 1 FROM users WHERE users.email = ?)",
						List.<Object>of(email, codeHash, nowEpochSeconds, maxAttempts, email)),
				new D1BatchStatement(
						"DELETE FROM pending_registrations WHERE email = ?"
								+ " AND code_hash = ? AND expires_at > ? AND attempts < ?"
								+ " AND changes() = 1",
						List.<Object>of(email, codeHash, nowEpochSeconds, maxAttempts)),
				new D1BatchStatement(
						"UPDATE pending_registrations SET attempts = attempts + 1"
								+ " WHERE email = ? AND expires_at > ? AND attempts < ?"
								+ " AND changes() = 0",
						List.<Object>of(email, nowEpochSeconds, maxAttempts))));
		long accountChanges = d1Client.batchChanges(results.get(0));
		if (accountChanges < 0 || accountChanges > 1) {
			throw new D1ApiException("Pending registration batch returned inconsistent results.");
		}
		return accountChanges == 1;
	}
}
