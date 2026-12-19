package com.vidyasetu.teacher.directory.dto;

import com.vidyasetu.teacher.dto.TeacherProfileRequest.TeachingExpertise;

public record TeacherDirectorySummary(
		String profileId,
		String fullName,
		String highestQualification,
		String specialization,
		TeachingExpertise teachingExpertise,
		double averageRating,
		int reviewCount) {
}
