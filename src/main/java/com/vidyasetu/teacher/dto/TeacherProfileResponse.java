package com.vidyasetu.teacher.dto;

public record TeacherProfileResponse(
		String profileId,
		String profileStatus,
		int version,
		String rejectionReason,
		TeacherProfileRequest.PersonalDetails personalDetails,
		TeacherProfileRequest.EducationDetails educationDetails,
		TeacherProfileRequest.TeachingExpertise teachingExpertise,
		TeacherProfileRequest.Availability availability) {
}
