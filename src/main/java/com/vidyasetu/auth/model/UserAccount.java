package com.vidyasetu.auth.model;

public record UserAccount(
		String id,
		String fullName,
		String email,
		String passwordHash,
		UserRole role) {
}
