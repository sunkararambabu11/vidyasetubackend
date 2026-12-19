package com.vidyasetu.announcement.controller;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.RestClientException;

import com.vidyasetu.announcement.service.AnnouncementExceptions.AnnouncementConflictException;
import com.vidyasetu.announcement.service.AnnouncementExceptions.AnnouncementNotFoundException;
import com.vidyasetu.announcement.service.AnnouncementExceptions.AnnouncementWriteException;
import com.vidyasetu.catalog.dto.ApiResponse;
import com.vidyasetu.cloudflare.D1ApiException;

@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice(assignableTypes = {
		AdminAnnouncementController.class,
		AnnouncementController.class
})
public class AnnouncementExceptionHandler {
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

	@ExceptionHandler(AnnouncementConflictException.class)
	@ResponseStatus(HttpStatus.CONFLICT)
	public ApiResponse<Void> handleConflict(AnnouncementConflictException exception) {
		return ApiResponse.failure(exception.getMessage());
	}

	@ExceptionHandler(AnnouncementNotFoundException.class)
	@ResponseStatus(HttpStatus.NOT_FOUND)
	public ApiResponse<Void> handleNotFound(AnnouncementNotFoundException exception) {
		return ApiResponse.failure(exception.getMessage());
	}

	@ExceptionHandler(AnnouncementWriteException.class)
	@ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
	public ApiResponse<Void> handlePostReadFailure(AnnouncementWriteException exception) {
		return ApiResponse.failure(exception.getMessage());
	}

	@ExceptionHandler({D1ApiException.class, RestClientException.class})
	@ResponseStatus(HttpStatus.BAD_GATEWAY)
	public ApiResponse<Void> handleDatabaseFailure() {
		return ApiResponse.failure("The announcement service is currently unavailable.");
	}
}
