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
			List<String> sportsAndActivities,
			List<StudentProfileRequest.LearningArea> areas,
			String categoryName,
			String subcategoryName) {

		public LearningNeeds(
				String categoryId,
				String subcategoryId,
				String description,
				String preferredLearningMode,
				List<String> jobPreparationInterests,
				List<String> sportsAndActivities) {
			this(categoryId, subcategoryId, description, preferredLearningMode, jobPreparationInterests,
					sportsAndActivities,
					categoryId == null || subcategoryId == null ? List.of()
							: List.of(new StudentProfileRequest.LearningArea(
									categoryId, List.of(subcategoryId))),
					null,
					null);
		}

		public LearningNeeds(
				String categoryId,
				String subcategoryId,
				String description,
				String preferredLearningMode,
				List<String> jobPreparationInterests,
				List<String> sportsAndActivities,
				List<StudentProfileRequest.LearningArea> areas) {
			this(categoryId, subcategoryId, description, preferredLearningMode, jobPreparationInterests,
					sportsAndActivities, areas, null, null);
		}
	}

	public record Availability(
			List<String> preferredDays,
			String preferredSession,
			String startTime,
			String endTime,
			String learningMode) {
	}
}
