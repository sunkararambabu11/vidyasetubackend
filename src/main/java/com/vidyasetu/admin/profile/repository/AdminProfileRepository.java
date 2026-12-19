package com.vidyasetu.admin.profile.repository;

import java.util.List;
import java.util.Optional;

import com.vidyasetu.admin.profile.dto.AdminProfileStatus;
import com.vidyasetu.admin.profile.dto.AdminProfileSummary;
import com.vidyasetu.admin.profile.dto.AdminProfileReviewRequest;

public interface AdminProfileRepository {
	List<AdminProfileSummary> findSummaries(
			AdminProfileType type,
			AdminProfileStatus status,
			int limit,
			int offset);

	Optional<String> findUserId(AdminProfileType type, String profileId);

	boolean review(
			AdminProfileType type,
			String profileId,
			int expectedVersion,
			String adminUserId,
			AdminProfileReviewRequest.Decision decision,
			String rejectionReason);

	boolean delete(AdminProfileType type, String profileId, int expectedVersion);
}
