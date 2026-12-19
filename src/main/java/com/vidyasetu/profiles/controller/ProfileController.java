package com.vidyasetu.profiles.controller;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.vidyasetu.catalog.dto.ApiResponse;
import com.vidyasetu.student.dto.StudentProfileSubmitRequest;
import com.vidyasetu.student.service.StudentProfileService;
import com.vidyasetu.teacher.service.TeacherProfileService;

import jakarta.validation.Valid;

@Validated
@RestController
@RequestMapping("/api/v1/profiles")
public class ProfileController {
	private final StudentProfileService studentProfileService;
	private final TeacherProfileService teacherProfileService;

	public ProfileController(
			StudentProfileService studentProfileService,
			TeacherProfileService teacherProfileService) {
		this.studentProfileService = studentProfileService;
		this.teacherProfileService = teacherProfileService;
	}

	@GetMapping("/me")
	public ApiResponse<?> get(
			@AuthenticationPrincipal String userId,
			Authentication authentication) {
		if (authentication.getAuthorities().stream()
				.anyMatch(authority -> "ROLE_TEACHER".equals(authority.getAuthority()))) {
			return ApiResponse.success(
					"Teacher profile retrieved successfully.",
					teacherProfileService.getByUserId(userId));
		}
		return ApiResponse.success(
				"Student profile retrieved successfully.",
				studentProfileService.getByUserId(userId));
	}

	@PostMapping("/submit")
	public ApiResponse<?> submit(
			@AuthenticationPrincipal String userId,
			Authentication authentication,
			@Valid @RequestBody StudentProfileSubmitRequest request) {
		if (authentication.getAuthorities().stream()
				.anyMatch(authority -> "ROLE_TEACHER".equals(authority.getAuthority()))) {
			return ApiResponse.success(
					"Teacher profile submitted for review.",
					teacherProfileService.submit(userId, request));
		}
		return ApiResponse.success(
				"Student profile submitted for review.",
				studentProfileService.submit(userId, request));
	}
}
