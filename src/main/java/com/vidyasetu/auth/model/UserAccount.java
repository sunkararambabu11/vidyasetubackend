package com.vidyasetu.auth.model;

public record UserAccount(
		String id,
		String fullName,
		String email,
		String passwordHash,
		UserRole role,
		long sessionVersion) {
	public UserAccount(String id, String fullName, String email, String passwordHash, UserRole role) {
		this(id, fullName, email, passwordHash, role, 0);
	}
}
