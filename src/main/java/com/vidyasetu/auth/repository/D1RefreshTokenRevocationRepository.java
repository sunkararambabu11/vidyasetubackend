package com.vidyasetu.auth.repository;

import java.util.List;

import org.springframework.stereotype.Repository;

import com.vidyasetu.cloudflare.CloudflareD1Client;

@Repository
public class D1RefreshTokenRevocationRepository implements RefreshTokenRevocationRepository {
	private final CloudflareD1Client d1Client;

	public D1RefreshTokenRevocationRepository(CloudflareD1Client d1Client) {
		this.d1Client = d1Client;
	}

	@Override
	public boolean isRevoked(String tokenHash) {
		return !d1Client.queryRows(
				"SELECT 1 FROM refresh_token_revocations WHERE token_hash = ? "
						+ "AND expires_at > CAST(strftime('%s', 'now') AS INTEGER) LIMIT 1",
				List.<Object>of(tokenHash))
				.isEmpty();
	}

	@Override
	public void revoke(String tokenHash, long expiresAtEpochSecond) {
		d1Client.changes(
				"DELETE FROM refresh_token_revocations "
						+ "WHERE expires_at <= CAST(strftime('%s', 'now') AS INTEGER)",
				List.of());
		d1Client.changes(
				"INSERT INTO refresh_token_revocations (token_hash, expires_at) VALUES (?, ?) "
						+ "ON CONFLICT(token_hash) DO NOTHING",
				List.<Object>of(tokenHash, expiresAtEpochSecond));
	}
}
