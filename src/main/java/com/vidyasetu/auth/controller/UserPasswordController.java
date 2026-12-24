package com.vidyasetu.auth.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.vidyasetu.auth.dto.PublicPasswordResetRequest;
import com.vidyasetu.auth.service.AuthService;

import jakarta.validation.Valid;

@Validated
@RestController
@RequestMapping("/api/v1/users/passwords")
public class UserPasswordController {
	private final AuthService authService;

	public UserPasswordController(AuthService authService) {
		this.authService = authService;
	}

	@PostMapping
	public ResponseEntity<Void> resetPassword(
			@Valid @RequestBody PublicPasswordResetRequest request) {
		authService.resetPasswordByEmail(request);
		return ResponseEntity.noContent().build();
	}
}
