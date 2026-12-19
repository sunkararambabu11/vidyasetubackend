package com.vidyasetu.teacher.review.dto;

import java.util.List;

public record TeacherReviewFeed(
		double averageRating,
		int reviewCount,
		List<TeacherReviewResponse> reviews) {
}
