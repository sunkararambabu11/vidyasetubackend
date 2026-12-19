package com.vidyasetu.student.controller;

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
import com.vidyasetu.student.dto.StudentProfileRequest;
import com.vidyasetu.student.dto.StudentProfileResponse;
import com.vidyasetu.student.dto.StudentProfileUpdateRequest;
import com.vidyasetu.student.service.StudentProfileService;

import jakarta.validation.Valid;

@Validated
@RestController
@RequestMapping("/api/v1")
public class StudentProfileController {
	private final StudentProfileService studentProfileService;

	public StudentProfileController(StudentProfileService studentProfileService) {
		this.studentProfileService = studentProfileService;
	}

	@PostMapping("/student/profile")
	public ResponseEntity<ApiResponse<StudentProfileResponse>> create(
			@AuthenticationPrincipal String userId,
			@Valid @RequestBody StudentProfileRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED).body(
				ApiResponse.success(
						"Student profile created successfully.",
						studentProfileService.create(userId, request)));
	}

	@PutMapping("/student/profile")
	public ApiResponse<StudentProfileResponse> update(
			@AuthenticationPrincipal String userId,
			@Valid @RequestBody StudentProfileUpdateRequest request) {
		return ApiResponse.success(
				"Student profile saved as a draft.",
				studentProfileService.update(userId, request));
	}

	@GetMapping("/student/profile")
	public ApiResponse<StudentProfileResponse> get(@AuthenticationPrincipal String userId) {
		return ApiResponse.success(
				"Student profile retrieved successfully.",
				studentProfileService.getByUserId(userId));
	}

}
