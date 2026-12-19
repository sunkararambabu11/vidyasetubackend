package com.vidyasetu.teacher.review.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.vidyasetu.catalog.dto.ApiResponse;
import com.vidyasetu.teacher.review.dto.TeacherReviewFeed;
import com.vidyasetu.teacher.review.dto.TeacherReviewRequest;
import com.vidyasetu.teacher.review.dto.TeacherReviewResponse;
import com.vidyasetu.teacher.review.service.TeacherReviewService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

@Validated
@RestController
@RequestMapping("/api/v1/teachers/{teacherProfileId}/reviews")
public class TeacherReviewController {
	private final TeacherReviewService teacherReviewService;

	public TeacherReviewController(TeacherReviewService teacherReviewService) {
		this.teacherReviewService = teacherReviewService;
	}

	@GetMapping
	public ApiResponse<TeacherReviewFeed> list(
			@PathVariable String teacherProfileId,
			@RequestParam(defaultValue = "50") @Min(1) @Max(100) int limit,
			@RequestParam(defaultValue = "0") @Min(0) @Max(100000) int offset) {
		return ApiResponse.success(
				"Teacher reviews retrieved successfully.",
				teacherReviewService.list(teacherProfileId, limit, offset));
	}

	@GetMapping("/me")
	public ApiResponse<TeacherReviewResponse> getMyReview(
			@PathVariable String teacherProfileId,
			@AuthenticationPrincipal String studentUserId) {
		return ApiResponse.success(
				"Your teacher review retrieved successfully.",
				teacherReviewService.getMyReview(teacherProfileId, studentUserId));
	}

	@PostMapping
	public ApiResponse<TeacherReviewResponse> create(
			@PathVariable String teacherProfileId,
			@AuthenticationPrincipal String studentUserId,
			@Valid @RequestBody TeacherReviewRequest request) {
		return ApiResponse.success(
				"Teacher review published successfully.",
				teacherReviewService.create(teacherProfileId, studentUserId, request));
	}

	@PutMapping("/me")
	public ApiResponse<TeacherReviewResponse> update(
			@PathVariable String teacherProfileId,
			@AuthenticationPrincipal String studentUserId,
			@Valid @RequestBody TeacherReviewRequest request) {
		return ApiResponse.success(
				"Your teacher review updated successfully.",
				teacherReviewService.update(teacherProfileId, studentUserId, request));
	}
}
