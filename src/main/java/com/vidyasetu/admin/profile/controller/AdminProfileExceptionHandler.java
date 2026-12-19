package com.vidyasetu.admin.profile.controller;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.RestClientException;

import com.vidyasetu.admin.profile.service.AdminProfileExceptions.AdminProfileConflictException;
import com.vidyasetu.admin.profile.service.AdminProfileExceptions.AdminProfileNotFoundException;
import com.vidyasetu.admin.profile.service.AdminProfileExceptions.InvalidAdminProfileReviewException;
import com.vidyasetu.catalog.dto.ApiResponse;
import com.vidyasetu.cloudflare.D1ApiException;
import com.vidyasetu.student.service.StudentProfileExceptions.InvalidStudentProfileException;
import com.vidyasetu.student.service.StudentProfileExceptions.StudentProfileConflictException;
import com.vidyasetu.student.service.StudentProfileExceptions.StudentProfileNotFoundException;

@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice(assignableTypes = AdminProfileController.class)
public class AdminProfileExceptionHandler {
	@ExceptionHandler(MethodArgumentNotValidException.class)
	@ResponseStatus(HttpStatus.BAD_REQUEST)
	public ApiResponse<Void> handleValidation(MethodArgumentNotValidException exception) {
		String message = exception.getBindingResult().getFieldErrors().stream()
				.findFirst()
				.map(error -> error.getField() + ": " + error.getDefaultMessage())
				.orElse("Request validation failed.");
		return ApiResponse.failure(message);
	}

	@ExceptionHandler(HttpMessageNotReadableException.class)
	@ResponseStatus(HttpStatus.BAD_REQUEST)
	public ApiResponse<Void> handleUnreadableBody() {
		return ApiResponse.failure("Request body must be valid JSON.");
	}

	@ExceptionHandler({
			InvalidAdminProfileReviewException.class,
			InvalidStudentProfileException.class
	})
	@ResponseStatus(HttpStatus.UNPROCESSABLE_CONTENT)
	public ApiResponse<Void> handleInvalidProfile(RuntimeException exception) {
		return ApiResponse.failure(exception.getMessage());
	}

	@ExceptionHandler({
			AdminProfileConflictException.class,
			StudentProfileConflictException.class
	})
	@ResponseStatus(HttpStatus.CONFLICT)
	public ApiResponse<Void> handleConflict(RuntimeException exception) {
		return ApiResponse.failure(exception.getMessage());
	}

	@ExceptionHandler({AdminProfileNotFoundException.class, StudentProfileNotFoundException.class})
	@ResponseStatus(HttpStatus.NOT_FOUND)
	public ApiResponse<Void> handleNotFound(RuntimeException exception) {
		return ApiResponse.failure(exception.getMessage());
	}

	@ExceptionHandler({D1ApiException.class, RestClientException.class})
	@ResponseStatus(HttpStatus.BAD_GATEWAY)
	public ApiResponse<Void> handleDatabaseFailure() {
		return ApiResponse.failure("The admin profile database is currently unavailable.");
	}
}
