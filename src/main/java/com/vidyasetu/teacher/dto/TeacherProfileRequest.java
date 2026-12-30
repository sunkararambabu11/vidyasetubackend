package com.vidyasetu.teacher.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record TeacherProfileRequest(
		@NotNull @Valid PersonalDetails personalDetails,
		@NotNull @Valid EducationDetails educationDetails,
		@NotNull @Valid TeachingExpertise teachingExpertise,
		@NotNull @Valid Availability availability) {

	public record PersonalDetails(
			@NotBlank @Size(max = 120) String fullName,
			@NotBlank @Email @Size(max = 254) String email,
			@NotBlank @Pattern(regexp = "^[+0-9() .-]{7,20}$") String phoneNumber,
			@Pattern(regexp = "^$|^[+0-9() .-]{7,20}$") String alternatePhoneNumber,
			@NotBlank @Size(max = 500) String address) {
	}

	public record EducationDetails(
			@NotBlank @Size(max = 120) String highestQualification,
			@NotBlank @Size(max = 160) String specialization,
			@NotNull @Min(1900) @Max(2100) Integer graduationYear) {
	}

	public record TeachingExpertise(
			@NotEmpty @Size(max = 30) List<@NotNull @Valid TeachingArea> areas,
			@NotBlank @Size(max = 80) String teachingMode) {
	}

	public record TeachingArea(
			@NotBlank String categoryId,
			@NotBlank String subcategoryId,
			@NotBlank @Size(max = 5000) String description,
			@NotNull @Min(0) @Max(60) Integer experienceYears,
			@Size(max = 9) List<@NotBlank @Size(max = 40) String> classGrades,
			@Size(max = 30) List<@NotBlank @Size(max = 120) String> degreeCourses,
			@Size(max = 50) List<@NotBlank @Size(max = 120) String> degreeBranches,
			@Size(max = 50) List<@NotBlank @Size(max = 120) String> subcategoryIds,
			String categoryName,
			String subcategoryName,
			@Size(max = 50) List<String> subcategoryNames) {
		public TeachingArea(
				String categoryId,
				String subcategoryId,
				String description,
				Integer experienceYears,
				List<String> classGrades,
				List<String> degreeCourses,
				List<String> degreeBranches) {
			this(categoryId, subcategoryId, description, experienceYears, classGrades, degreeCourses,
					degreeBranches,
					subcategoryId == null ? List.of() : List.of(subcategoryId),
					null, null, List.of());
		}

		public TeachingArea(
				String categoryId,
				String subcategoryId,
				String description,
				Integer experienceYears,
				List<String> classGrades,
				List<String> degreeCourses,
				List<String> degreeBranches,
				List<String> subcategoryIds) {
			this(categoryId, subcategoryId, description, experienceYears, classGrades, degreeCourses,
					degreeBranches, subcategoryIds, null, null, List.of());
		}
	}

	public record Availability(
			@NotEmpty @Size(max = 7) List<@NotBlank @Size(max = 20) String> availableDays,
			@NotBlank @Pattern(regexp = "^([01]\\d|2[0-3]):[0-5]\\d$") String startTime,
			@NotBlank @Pattern(regexp = "^([01]\\d|2[0-3]):[0-5]\\d$") String endTime,
			@NotNull @Size(max = 20) List<@NotNull @Valid TimeSlot> additionalTimeSlots,
			@NotBlank @Size(max = 80) String teachingMode) {
	}

	public record TimeSlot(
			@NotBlank @Pattern(regexp = "^([01]\\d|2[0-3]):[0-5]\\d$") String startTime,
			@NotBlank @Pattern(regexp = "^([01]\\d|2[0-3]):[0-5]\\d$") String endTime) {
	}
}
