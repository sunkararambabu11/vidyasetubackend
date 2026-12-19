package com.vidyasetu.teacher.directory.dto;

import com.vidyasetu.teacher.dto.TeacherProfileRequest.Availability;
import com.vidyasetu.teacher.dto.TeacherProfileRequest.EducationDetails;
import com.vidyasetu.teacher.dto.TeacherProfileRequest.TeachingExpertise;

public record TeacherDirectoryDetails(
		String profileId,
		String fullName,
		EducationDetails educationDetails,
		TeachingExpertise teachingExpertise,
		Availability availability,
		double averageRating,
		int reviewCount) {
}
