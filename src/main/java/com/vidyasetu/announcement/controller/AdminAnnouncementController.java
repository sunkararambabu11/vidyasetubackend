package com.vidyasetu.announcement.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.vidyasetu.announcement.dto.AnnouncementRequest;
import com.vidyasetu.announcement.dto.AnnouncementResponse;
import com.vidyasetu.announcement.service.AnnouncementService;
import com.vidyasetu.catalog.dto.ApiResponse;

import jakarta.validation.Valid;

@Validated
@RestController
@RequestMapping("/api/v1/admin/announcements")
public class AdminAnnouncementController {
	private final AnnouncementService announcementService;

	public AdminAnnouncementController(AnnouncementService announcementService) {
		this.announcementService = announcementService;
	}

	@PostMapping
	public ResponseEntity<ApiResponse<AnnouncementResponse>> create(
			@AuthenticationPrincipal String adminUserId,
			@Valid @RequestBody AnnouncementRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED).body(
				ApiResponse.success(
						"Announcement published successfully.",
						announcementService.create(adminUserId, request)));
	}

	@PutMapping("/{announcementId}")
	public ApiResponse<AnnouncementResponse> update(
			@PathVariable String announcementId,
			@Valid @RequestBody AnnouncementRequest request) {
		return ApiResponse.success(
				"Announcement updated successfully.",
				announcementService.update(announcementId, request));
	}

	@DeleteMapping("/{announcementId}")
	public ApiResponse<Void> delete(@PathVariable String announcementId) {
		announcementService.delete(announcementId);
		return ApiResponse.success("Announcement permanently deleted.", null);
	}
}
