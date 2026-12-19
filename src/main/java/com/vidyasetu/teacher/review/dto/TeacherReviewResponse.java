package com.vidyasetu.teacher.review.dto;

public record TeacherReviewResponse(
		String reviewId,
		String teacherProfileId,
		int rating,
		String reviewText,
		String createdAt,
		String updatedAt) {
}
