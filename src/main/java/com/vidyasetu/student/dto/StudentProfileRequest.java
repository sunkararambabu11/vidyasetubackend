package com.vidyasetu.student.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record StudentProfileRequest(
		@NotNull @Valid PersonalDetails personalDetails,
		@NotNull @Valid EducationDetails educationDetails,
		@NotNull @Valid LearningNeeds learningNeeds,
		@NotNull @Valid Availability availability) {

	public enum ProfileFor {
		MYSELF,
		MY_CHILD
	}

	public record PersonalDetails(
			@NotBlank @Size(max = 120) String fullName,
			@NotBlank @Email @Size(max = 254) String email,
			@NotBlank @Pattern(regexp = "^[+0-9() .-]{7,20}$") String phoneNumber,
			@Pattern(regexp = "^$|^[+0-9() .-]{7,20}$") String alternatePhoneNumber,
			@NotBlank @Size(max = 500) String address,
			@NotNull ProfileFor profileFor,
			@Size(max = 120) String guardianName,
			@Pattern(regexp = "^$|^[+0-9() .-]{7,20}$") String guardianPhoneNumber) {
	}

	public record EducationDetails(
			@NotBlank @Size(max = 80) String educationCategory,
			@NotBlank @Size(max = 80) String educationLevel,
			@Size(max = 40) String classGrade,
			@Size(max = 120) String degree,
			@Size(max = 120) String branch,
			@Size(max = 80) String currentYearSemester,
			@NotBlank @Size(max = 80) String preferredLanguage) {
	}

	public record LearningNeeds(
			String categoryId,
			String subcategoryId,
			@NotBlank @Size(max = 5000) String description,
			@NotBlank @Size(max = 80) String preferredLearningMode,
			@Size(max = 20) List<@NotBlank @Size(max = 120) String> jobPreparationInterests,
			@Size(max = 30) List<@NotBlank @Size(max = 120) String> sportsAndActivities,
			@Size(max = 30) List<@Valid LearningArea> areas) {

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
							: List.of(new LearningArea(categoryId, List.of(subcategoryId))));
		}
	}

	public record LearningArea(
			@NotBlank String categoryId,
			@NotEmpty @Size(max = 50) List<@NotBlank @Size(max = 120) String> subcategoryIds,
			String categoryName,
			String subcategoryName,
			@Size(max = 50) List<String> subcategoryNames) {
		public LearningArea(
				String categoryId,
				List<String> subcategoryIds) {
			this(categoryId, subcategoryIds, null, null, List.of());
		}
	}

	public record Availability(
			@NotEmpty @Size(max = 7) List<@NotBlank @Size(max = 20) String> preferredDays,
			@NotBlank @Size(max = 80) String preferredSession,
			@NotBlank @Pattern(regexp = "^([01]\\d|2[0-3]):[0-5]\\d$") String startTime,
			@NotBlank @Pattern(regexp = "^([01]\\d|2[0-3]):[0-5]\\d$") String endTime,
			@NotBlank @Size(max = 80) String learningMode) {
	}
}
