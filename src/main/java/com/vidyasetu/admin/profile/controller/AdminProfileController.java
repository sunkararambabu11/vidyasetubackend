package com.vidyasetu.admin.profile.controller;

import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.vidyasetu.admin.profile.dto.AdminProfileReviewRequest;
import com.vidyasetu.admin.profile.dto.AdminProfileStatus;
import com.vidyasetu.admin.profile.dto.AdminProfileSummary;
import com.vidyasetu.admin.profile.repository.AdminProfileType;
import com.vidyasetu.admin.profile.service.AdminProfileService;
import com.vidyasetu.catalog.dto.ApiResponse;
import com.vidyasetu.student.dto.StudentProfileSubmitRequest;
import com.vidyasetu.student.dto.StudentProfileResponse;
import com.vidyasetu.student.dto.StudentProfileUpdateRequest;
import com.vidyasetu.teacher.dto.TeacherProfileResponse;
import com.vidyasetu.teacher.dto.TeacherProfileUpdateRequest;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

@Validated
@RestController
@RequestMapping("/api/v1/admin/profiles")
public class AdminProfileController {
	private final AdminProfileService adminProfileService;

	public AdminProfileController(AdminProfileService adminProfileService) {
		this.adminProfileService = adminProfileService;
	}

	@GetMapping("/students")
	public ApiResponse<List<AdminProfileSummary>> listStudents(
			@RequestParam(defaultValue = "PENDING") AdminProfileStatus status,
			@RequestParam(defaultValue = "50") @Min(1) @Max(100) int limit,
			@RequestParam(defaultValue = "0") @Min(0) int offset) {
		return ApiResponse.success(
				"Student profiles retrieved successfully.",
				adminProfileService.list(AdminProfileType.STUDENT, status, limit, offset));
	}

	@GetMapping("/teachers")
	public ApiResponse<List<AdminProfileSummary>> listTeachers(
			@RequestParam(defaultValue = "PENDING") AdminProfileStatus status,
			@RequestParam(defaultValue = "50") @Min(1) @Max(100) int limit,
			@RequestParam(defaultValue = "0") @Min(0) int offset) {
		return ApiResponse.success(
				"Teacher profiles retrieved successfully.",
				adminProfileService.list(AdminProfileType.TEACHER, status, limit, offset));
	}

	@GetMapping("/students/{profileId}")
	public ApiResponse<StudentProfileResponse> getStudent(@PathVariable String profileId) {
		return ApiResponse.success(
				"Student profile retrieved successfully.",
				adminProfileService.getStudent(profileId));
	}

	@GetMapping("/teachers/{profileId}")
	public ApiResponse<TeacherProfileResponse> getTeacher(@PathVariable String profileId) {
		return ApiResponse.success(
				"Teacher profile retrieved successfully.",
				adminProfileService.getTeacher(profileId));
	}

	@PutMapping("/students/{profileId}")
	public ApiResponse<StudentProfileResponse> updateStudent(
			@PathVariable String profileId,
			@Valid @RequestBody StudentProfileUpdateRequest request) {
		return ApiResponse.success(
				"Student profile updated by admin and saved as a draft.",
				adminProfileService.updateStudent(profileId, request));
	}

	@PutMapping("/teachers/{profileId}")
	public ApiResponse<TeacherProfileResponse> updateTeacher(
			@PathVariable String profileId,
			@Valid @RequestBody TeacherProfileUpdateRequest request) {
		return ApiResponse.success(
				"Teacher profile updated by admin and saved as a draft.",
				adminProfileService.updateTeacher(profileId, request));
	}

	@PostMapping("/students/{profileId}/submit")
	public ApiResponse<StudentProfileResponse> submitStudent(
			@PathVariable String profileId,
			@Valid @RequestBody StudentProfileSubmitRequest request) {
		return ApiResponse.success(
				"Student profile submitted for review by admin.",
				adminProfileService.submitStudent(profileId, request));
	}

	@PostMapping("/teachers/{profileId}/submit")
	public ApiResponse<TeacherProfileResponse> submitTeacher(
			@PathVariable String profileId,
			@Valid @RequestBody StudentProfileSubmitRequest request) {
		return ApiResponse.success(
				"Teacher profile submitted for review by admin.",
				adminProfileService.submitTeacher(profileId, request));
	}

	@PostMapping("/students/{profileId}/review")
	public ApiResponse<StudentProfileResponse> reviewStudent(
			@PathVariable String profileId,
			@AuthenticationPrincipal String adminUserId,
			@Valid @RequestBody AdminProfileReviewRequest request) {
		return ApiResponse.success(
				"Student profile review completed.",
				adminProfileService.reviewStudent(profileId, adminUserId, request));
	}

	@PostMapping("/teachers/{profileId}/review")
	public ApiResponse<TeacherProfileResponse> reviewTeacher(
			@PathVariable String profileId,
			@AuthenticationPrincipal String adminUserId,
			@Valid @RequestBody AdminProfileReviewRequest request) {
		return ApiResponse.success(
				"Teacher profile review completed.",
				adminProfileService.reviewTeacher(profileId, adminUserId, request));
	}

	@DeleteMapping("/students/{profileId}")
	public ApiResponse<Void> deleteStudent(
			@PathVariable String profileId,
			@RequestParam @Min(1) int expectedVersion) {
		adminProfileService.deleteStudent(profileId, expectedVersion);
		return ApiResponse.success("Student profile permanently deleted.", null);
	}

	@DeleteMapping("/teachers/{profileId}")
	public ApiResponse<Void> deleteTeacher(
			@PathVariable String profileId,
			@RequestParam @Min(1) int expectedVersion) {
		adminProfileService.deleteTeacher(profileId, expectedVersion);
		return ApiResponse.success("Teacher profile permanently deleted.", null);
	}
}
