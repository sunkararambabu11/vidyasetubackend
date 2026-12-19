package com.vidyasetu.student.dto;

import java.util.List;

public record StudentProfileResponse(
		String profileId,
		String profileStatus,
		int version,
		String rejectionReason,
		PersonalDetails personalDetails,
		EducationDetails educationDetails,
		LearningNeeds learningNeeds,
		Availability availability) {

	public record PersonalDetails(
			String fullName,
			String email,
			String phoneNumber,
			String alternatePhoneNumber,
			String address,
			String profileFor,
			String guardianName,
			String guardianPhoneNumber) {
	}

	public record EducationDetails(
			String educationCategory,
			String educationLevel,
			String classGrade,
			String degree,
			String branch,
			String currentYearSemester,
			String preferredLanguage) {
	}

	public record LearningNeeds(
			String categoryId,
			String subcategoryId,
			String description,
			String preferredLearningMode,
			List<String> jobPreparationInterests,
			List<String> sportsAndActivities) {
	}

	public record Availability(
			List<String> preferredDays,
			String preferredSession,
			String startTime,
			String endTime,
			String learningMode) {
	}
}
