package com.vidyasetu.teacher.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.vidyasetu.catalog.dto.ApiResponse;
import com.vidyasetu.teacher.dto.TeacherProfileRequest;
import com.vidyasetu.teacher.dto.TeacherProfileResponse;
import com.vidyasetu.teacher.dto.TeacherProfileUpdateRequest;
import com.vidyasetu.teacher.service.TeacherProfileService;

import jakarta.validation.Valid;

@Validated
@RestController
@RequestMapping("/api/v1")
public class TeacherProfileController {
	private final TeacherProfileService teacherProfileService;

	public TeacherProfileController(TeacherProfileService teacherProfileService) {
		this.teacherProfileService = teacherProfileService;
	}

	@PostMapping("/teacher/profile")
	public ResponseEntity<ApiResponse<TeacherProfileResponse>> create(
			@AuthenticationPrincipal String userId,
			@Valid @RequestBody TeacherProfileRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED).body(
				ApiResponse.success(
						"Teacher profile created successfully.",
						teacherProfileService.create(userId, request)));
	}

	@GetMapping("/teacher/profile")
	public ApiResponse<TeacherProfileResponse> get(@AuthenticationPrincipal String userId) {
		return ApiResponse.success(
				"Teacher profile retrieved successfully.",
				teacherProfileService.getByUserId(userId));
	}

	@PutMapping("/teacher/profile")
	public ApiResponse<TeacherProfileResponse> update(
			@AuthenticationPrincipal String userId,
			@Valid @RequestBody TeacherProfileUpdateRequest request) {
		return ApiResponse.success(
				"Teacher profile saved as a draft.",
				teacherProfileService.update(userId, request));
	}

}
