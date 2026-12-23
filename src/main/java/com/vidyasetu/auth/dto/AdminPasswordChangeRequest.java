package com.vidyasetu.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AdminPasswordChangeRequest(
		@Email @Size(max = 254) String email,
		String userId,
		String profileId,
		@NotBlank @Size(min = 8, max = 72) String newPassword,
		@NotBlank String confirmPassword) {
}
