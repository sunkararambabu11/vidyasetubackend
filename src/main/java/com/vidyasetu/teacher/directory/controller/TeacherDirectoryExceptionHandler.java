package com.vidyasetu.teacher.directory.controller;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.RestClientException;

import com.vidyasetu.catalog.dto.ApiResponse;
import com.vidyasetu.cloudflare.D1ApiException;
import com.vidyasetu.teacher.directory.service.TeacherDirectoryExceptions.TeacherDirectoryProfileNotFoundException;

@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice(assignableTypes = TeacherDirectoryController.class)
public class TeacherDirectoryExceptionHandler {
	@ExceptionHandler(TeacherDirectoryProfileNotFoundException.class)
	@ResponseStatus(HttpStatus.NOT_FOUND)
	public ApiResponse<Void> handleNotFound(TeacherDirectoryProfileNotFoundException exception) {
		return ApiResponse.failure(exception.getMessage());
	}

	@ExceptionHandler({D1ApiException.class, RestClientException.class})
	@ResponseStatus(HttpStatus.BAD_GATEWAY)
	public ApiResponse<Void> handleDatabaseFailure() {
		return ApiResponse.failure("The teacher directory is currently unavailable.");
	}
}
