package com.vidyasetu.auth.dto;

import com.vidyasetu.auth.model.UserAccount;
import com.vidyasetu.auth.model.UserRole;

public record UserResponse(String id, String fullName, String email, UserRole role) {
	public static UserResponse from(UserAccount user) {
		return new UserResponse(user.id(), user.fullName(), user.email(), user.role());
	}
}
