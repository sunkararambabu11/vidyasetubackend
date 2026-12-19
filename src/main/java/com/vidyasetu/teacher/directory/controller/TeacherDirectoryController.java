package com.vidyasetu.teacher.directory.controller;

import java.util.List;

import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.vidyasetu.catalog.dto.ApiResponse;
import com.vidyasetu.teacher.directory.dto.TeacherDirectoryDetails;
import com.vidyasetu.teacher.directory.dto.TeacherDirectorySummary;
import com.vidyasetu.teacher.directory.service.TeacherDirectoryService;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

@Validated
@RestController
@RequestMapping("/api/v1/teachers")
public class TeacherDirectoryController {
	private final TeacherDirectoryService teacherDirectoryService;

	public TeacherDirectoryController(TeacherDirectoryService teacherDirectoryService) {
		this.teacherDirectoryService = teacherDirectoryService;
	}

	@GetMapping
	public ApiResponse<List<TeacherDirectorySummary>> list(
			@RequestParam(defaultValue = "50") @Min(1) @Max(100) int limit,
			@RequestParam(defaultValue = "0") @Min(0) @Max(100000) int offset) {
		return ApiResponse.success(
				"Approved teachers retrieved successfully.",
				teacherDirectoryService.listApprovedTeachers(limit, offset));
	}

	@GetMapping("/{profileId}")
	public ApiResponse<TeacherDirectoryDetails> get(@PathVariable String profileId) {
		return ApiResponse.success(
				"Approved teacher details retrieved successfully.",
				teacherDirectoryService.getApprovedTeacher(profileId));
	}
}
