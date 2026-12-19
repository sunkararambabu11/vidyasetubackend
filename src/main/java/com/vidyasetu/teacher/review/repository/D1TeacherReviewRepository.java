package com.vidyasetu.teacher.review.repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Repository;

import com.vidyasetu.cloudflare.CloudflareD1Client;
import com.vidyasetu.teacher.review.dto.TeacherRatingSummary;
import com.vidyasetu.teacher.review.dto.TeacherReviewResponse;

import tools.jackson.databind.JsonNode;

@Repository
public class D1TeacherReviewRepository implements TeacherReviewRepository {
	private final CloudflareD1Client d1Client;

	public D1TeacherReviewRepository(CloudflareD1Client d1Client) {
		this.d1Client = d1Client;
	}

	@Override
	public boolean isApprovedTeacher(String teacherProfileId) {
		return !d1Client.queryRows(
				"SELECT 1 AS selected FROM teacher_profiles"
						+ " WHERE id = ? AND profile_status = 'APPROVED'"
						+ " AND approved_revision_id IS NOT NULL LIMIT 1",
				List.of(teacherProfileId)).isEmpty();
	}

	@Override
	public boolean create(
			String reviewId,
			String teacherProfileId,
			String studentUserId,
			int rating,
			String reviewText) {
		return d1Client.changes(
				"INSERT INTO teacher_reviews (id, teacher_profile_id, student_user_id, rating, review_text)"
						+ " SELECT ?, p.id, ?, ?, ? FROM teacher_profiles p"
						+ " WHERE p.id = ? AND p.profile_status = 'APPROVED'"
						+ " AND p.approved_revision_id IS NOT NULL"
						+ " ON CONFLICT (teacher_profile_id, student_user_id) DO NOTHING",
				List.of(reviewId, studentUserId, rating, reviewText, teacherProfileId)) == 1;
	}

	@Override
	public boolean update(String teacherProfileId, String studentUserId, int rating, String reviewText) {
		return d1Client.changes(
				"UPDATE teacher_reviews SET rating = ?, review_text = ?,"
						+ " updated_at = strftime('%Y-%m-%dT%H:%M:%fZ', 'now')"
						+ " WHERE teacher_profile_id = ? AND student_user_id = ?"
						+ " AND EXISTS (SELECT 1 FROM teacher_profiles p WHERE p.id = ?"
						+ " AND p.profile_status = 'APPROVED' AND p.approved_revision_id IS NOT NULL)",
				List.of(rating, reviewText, teacherProfileId, studentUserId, teacherProfileId)) == 1;
	}

	@Override
	public Optional<TeacherReviewResponse> findStudentReview(String teacherProfileId, String studentUserId) {
		return d1Client.queryRows(
				"SELECT id AS review_id, teacher_profile_id, rating, review_text, created_at, updated_at"
						+ " FROM teacher_reviews WHERE teacher_profile_id = ? AND student_user_id = ? LIMIT 1",
				List.of(teacherProfileId, studentUserId)).stream()
				.findFirst()
				.map(this::toResponse);
	}

	@Override
	public List<TeacherReviewResponse> findReviews(String teacherProfileId, int limit, int offset) {
		List<JsonNode> rows = d1Client.queryRows(
				"SELECT id AS review_id, teacher_profile_id, rating, review_text, created_at, updated_at"
						+ " FROM teacher_reviews WHERE teacher_profile_id = ?"
						+ " ORDER BY created_at DESC, id DESC LIMIT ? OFFSET ?",
				List.of(teacherProfileId, limit, offset));
		List<TeacherReviewResponse> reviews = new ArrayList<>();
		for (JsonNode row : rows) {
			reviews.add(toResponse(row));
		}
		return List.copyOf(reviews);
	}

	@Override
	public TeacherRatingSummary getRatingSummary(String teacherProfileId) {
		JsonNode row = d1Client.queryRows(
				"SELECT COALESCE(ROUND(AVG(rating), 1), 0) AS average_rating, COUNT(*) AS review_count"
						+ " FROM teacher_reviews WHERE teacher_profile_id = ?",
				List.of(teacherProfileId)).stream()
				.findFirst()
				.orElseThrow(() -> new IllegalStateException("D1 did not return the teacher rating summary."));
		return new TeacherRatingSummary(
				row.path("average_rating").asDouble(),
				row.path("review_count").asInt());
	}

	private TeacherReviewResponse toResponse(JsonNode row) {
		return new TeacherReviewResponse(
				text(row, "review_id"),
				text(row, "teacher_profile_id"),
				row.path("rating").asInt(),
				text(row, "review_text"),
				text(row, "created_at"),
				text(row, "updated_at"));
	}

	private String text(JsonNode row, String name) {
		JsonNode value = row.get(name);
		if (value == null || value.isNull()) {
			throw new IllegalStateException("Cloudflare D1 teacher review result is missing " + name + ".");
		}
		return value.asString();
	}
}
