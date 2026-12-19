package com.vidyasetu.catalog.controller;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.client.RestClientException;

import com.vidyasetu.catalog.dto.ApiResponse;
import com.vidyasetu.catalog.service.CatalogExceptions.CatalogConflictException;
import com.vidyasetu.catalog.service.CatalogExceptions.CatalogNotFoundException;
import com.vidyasetu.catalog.service.CatalogExceptions.InvalidCatalogRequestException;
import com.vidyasetu.cloudflare.D1ApiException;

@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice(assignableTypes = {CatalogController.class, AdminCatalogController.class})
public class CatalogExceptionHandler {
	@ExceptionHandler({
			MethodArgumentNotValidException.class,
			HttpMessageNotReadableException.class,
			MissingServletRequestParameterException.class,
			InvalidCatalogRequestException.class
	})
	@ResponseStatus(HttpStatus.BAD_REQUEST)
	public ApiResponse<Void> handleBadRequest(Exception exception) {
		if (exception instanceof MethodArgumentNotValidException validationException) {
			String message = validationException.getBindingResult().getFieldErrors().stream()
					.findFirst()
					.map(error -> error.getField() + ": " + error.getDefaultMessage())
					.orElse("Request validation failed.");
			return ApiResponse.failure(message);
		}
		if (exception instanceof MissingServletRequestParameterException missingParameter) {
			return ApiResponse.failure(missingParameter.getParameterName() + " is required.");
		}
		if (exception instanceof InvalidCatalogRequestException) {
			return ApiResponse.failure(exception.getMessage());
		}
		return ApiResponse.failure("Request body must be valid JSON.");
	}

	@ExceptionHandler(CatalogNotFoundException.class)
	@ResponseStatus(HttpStatus.NOT_FOUND)
	public ApiResponse<Void> handleNotFound(CatalogNotFoundException exception) {
		return ApiResponse.failure(exception.getMessage());
	}

	@ExceptionHandler(CatalogConflictException.class)
	@ResponseStatus(HttpStatus.CONFLICT)
	public ApiResponse<Void> handleConflict(CatalogConflictException exception) {
		return ApiResponse.failure(exception.getMessage());
	}

	@ExceptionHandler({D1ApiException.class, RestClientException.class})
	@ResponseStatus(HttpStatus.BAD_GATEWAY)
	public ApiResponse<Void> handleDatabaseFailure() {
		return ApiResponse.failure("The catalog database is currently unavailable.");
	}
}
