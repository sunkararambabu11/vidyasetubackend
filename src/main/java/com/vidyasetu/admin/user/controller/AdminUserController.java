package com.vidyasetu.admin.user.controller;

import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.vidyasetu.auth.dto.AdminPasswordChangeRequest;
import com.vidyasetu.auth.service.AuthService;
import com.vidyasetu.catalog.dto.ApiResponse;

import jakarta.validation.Valid;

@Validated
@RestController
@RequestMapping("/api/v1/admin/users")
public class AdminUserController {
	private final AuthService authService;

	public AdminUserController(AuthService authService) {
		this.authService = authService;
	}

	@PostMapping("/password")
	public ApiResponse<Void> changePassword(@Valid @RequestBody AdminPasswordChangeRequest request) {
		authService.changePasswordByAdmin(request);
		return ApiResponse.success("User password changed successfully.", null);
	}
}
