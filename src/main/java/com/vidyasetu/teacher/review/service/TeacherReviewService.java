package com.vidyasetu.teacher.review.service;

import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;

import com.vidyasetu.teacher.directory.service.TeacherDirectoryExceptions.TeacherDirectoryProfileNotFoundException;
import com.vidyasetu.teacher.review.dto.TeacherRatingSummary;
import com.vidyasetu.teacher.review.dto.TeacherReviewFeed;
import com.vidyasetu.teacher.review.dto.TeacherReviewRequest;
import com.vidyasetu.teacher.review.dto.TeacherReviewResponse;
import com.vidyasetu.teacher.review.repository.TeacherReviewRepository;
import com.vidyasetu.teacher.review.service.TeacherReviewExceptions.TeacherReviewConflictException;
import com.vidyasetu.teacher.review.service.TeacherReviewExceptions.TeacherReviewNotFoundException;

@Service
public class TeacherReviewService {
	private final TeacherReviewRepository teacherReviewRepository;

	public TeacherReviewService(TeacherReviewRepository teacherReviewRepository) {
		this.teacherReviewRepository = teacherReviewRepository;
	}

	public TeacherReviewFeed list(String teacherProfileId, int limit, int offset) {
		requireApprovedTeacher(teacherProfileId);
		TeacherRatingSummary summary = teacherReviewRepository.getRatingSummary(teacherProfileId);
		List<TeacherReviewResponse> reviews =
				teacherReviewRepository.findReviews(teacherProfileId, limit, offset);
		return new TeacherReviewFeed(summary.averageRating(), summary.reviewCount(), reviews);
	}

	public TeacherReviewResponse getMyReview(String teacherProfileId, String studentUserId) {
		requireApprovedTeacher(teacherProfileId);
		return teacherReviewRepository.findStudentReview(teacherProfileId, studentUserId)
				.orElseThrow(TeacherReviewNotFoundException::new);
	}

	public TeacherReviewResponse create(
			String teacherProfileId,
			String studentUserId,
			TeacherReviewRequest request) {
		requireApprovedTeacher(teacherProfileId);
		String reviewId = UUID.randomUUID().toString();
		if (!teacherReviewRepository.create(
				reviewId,
				teacherProfileId,
				studentUserId,
				request.rating(),
				request.reviewText().trim())) {
			if (teacherReviewRepository.findStudentReview(teacherProfileId, studentUserId).isPresent()) {
				throw new TeacherReviewConflictException(
						"You have already reviewed this teacher; update your existing review instead.");
			}
			requireApprovedTeacher(teacherProfileId);
			throw new TeacherReviewConflictException("Could not save your review; please retry.");
		}
		return getMyReview(teacherProfileId, studentUserId);
	}

	public TeacherReviewResponse update(
			String teacherProfileId,
			String studentUserId,
			TeacherReviewRequest request) {
		requireApprovedTeacher(teacherProfileId);
		if (!teacherReviewRepository.update(
				teacherProfileId, studentUserId, request.rating(), request.reviewText().trim())) {
			throw new TeacherReviewNotFoundException();
		}
		return getMyReview(teacherProfileId, studentUserId);
	}

	private void requireApprovedTeacher(String teacherProfileId) {
		if (!teacherReviewRepository.isApprovedTeacher(teacherProfileId)) {
			throw new TeacherDirectoryProfileNotFoundException();
		}
	}
}
