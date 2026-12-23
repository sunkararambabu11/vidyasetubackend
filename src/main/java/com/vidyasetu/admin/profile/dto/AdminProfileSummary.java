package com.vidyasetu.admin.profile.dto;

public record AdminProfileSummary(
		String profileId,
		String fullName,
		String userId,
		String profileStatus,
		int version,
		String updatedAt) {
}
