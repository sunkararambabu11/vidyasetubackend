package com.vidyasetu.teacher.review.repository;

import java.util.List;
import java.util.Optional;

import com.vidyasetu.teacher.review.dto.TeacherRatingSummary;
import com.vidyasetu.teacher.review.dto.TeacherReviewResponse;

public interface TeacherReviewRepository {
	boolean isApprovedTeacher(String teacherProfileId);

	boolean create(
			String reviewId,
			String teacherProfileId,
			String studentUserId,
			int rating,
			String reviewText);

	boolean update(String teacherProfileId, String studentUserId, int rating, String reviewText);

	Optional<TeacherReviewResponse> findStudentReview(String teacherProfileId, String studentUserId);

	List<TeacherReviewResponse> findReviews(String teacherProfileId, int limit, int offset);

	TeacherRatingSummary getRatingSummary(String teacherProfileId);
}
