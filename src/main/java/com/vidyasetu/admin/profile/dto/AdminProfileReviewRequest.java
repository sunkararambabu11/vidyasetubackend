package com.vidyasetu.admin.profile.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record AdminProfileReviewRequest(
		@NotNull @Positive Integer expectedVersion,
		@NotNull Decision decision,
		@Size(max = 1000) String rejectionReason) {

	public enum Decision {
		APPROVE,
		REJECT
	}
}
