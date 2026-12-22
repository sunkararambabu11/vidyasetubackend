package com.vidyasetu.auth.repository;

public interface RefreshTokenRevocationRepository {
	boolean isRevoked(String tokenHash);

	void revoke(String tokenHash, long expiresAtEpochSecond);
}
