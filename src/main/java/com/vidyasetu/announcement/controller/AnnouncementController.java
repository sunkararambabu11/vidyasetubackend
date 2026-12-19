package com.vidyasetu.announcement.controller;

import java.util.List;

import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.vidyasetu.announcement.dto.AnnouncementResponse;
import com.vidyasetu.announcement.service.AnnouncementService;
import com.vidyasetu.catalog.dto.ApiResponse;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

@Validated
@RestController
@RequestMapping("/api/v1/announcements")
public class AnnouncementController {
	private final AnnouncementService announcementService;

	public AnnouncementController(AnnouncementService announcementService) {
		this.announcementService = announcementService;
	}

	@GetMapping
	public ApiResponse<List<AnnouncementResponse>> list(
			@RequestParam(defaultValue = "50") @Min(1) @Max(100) int limit,
			@RequestParam(defaultValue = "0") @Min(0) @Max(100000) int offset) {
		return ApiResponse.success(
				"Announcements retrieved successfully.",
				announcementService.list(limit, offset));
	}
}
