package com.vidyasetu.student.controller;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.RestClientException;

import com.vidyasetu.catalog.dto.ApiResponse;
import com.vidyasetu.cloudflare.D1ApiException;
import com.vidyasetu.student.service.StudentProfileExceptions.InvalidStudentProfileException;
import com.vidyasetu.student.service.StudentProfileExceptions.StudentProfileConflictException;
import com.vidyasetu.student.service.StudentProfileExceptions.StudentProfileNotFoundException;

@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice(assignableTypes = StudentProfileController.class)
public class StudentProfileExceptionHandler {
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

	@ExceptionHandler(InvalidStudentProfileException.class)
	@ResponseStatus(HttpStatus.UNPROCESSABLE_CONTENT)
	public ApiResponse<Void> handleInvalidProfile(InvalidStudentProfileException exception) {
		return ApiResponse.failure(exception.getMessage());
	}

	@ExceptionHandler(StudentProfileNotFoundException.class)
	@ResponseStatus(HttpStatus.NOT_FOUND)
	public ApiResponse<Void> handleNotFound(StudentProfileNotFoundException exception) {
		return ApiResponse.failure(exception.getMessage());
	}

	@ExceptionHandler(StudentProfileConflictException.class)
	@ResponseStatus(HttpStatus.CONFLICT)
	public ApiResponse<Void> handleConflict(StudentProfileConflictException exception) {
		return ApiResponse.failure(exception.getMessage());
	}

	@ExceptionHandler({D1ApiException.class, RestClientException.class})
	@ResponseStatus(HttpStatus.BAD_GATEWAY)
	public ApiResponse<Void> handleDatabaseFailure() {
		return ApiResponse.failure("The student profile database is currently unavailable.");
	}
}
