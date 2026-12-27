package com.vidyasetu.auth.controller;

import java.util.LinkedHashMap;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.RestClientException;

import com.vidyasetu.auth.dto.ApiErrorResponse;
import com.vidyasetu.auth.service.AuthExceptions.AccountNotFoundException;
import com.vidyasetu.auth.service.AuthExceptions.DuplicateEmailException;
import com.vidyasetu.auth.service.AuthExceptions.InvalidCredentialsException;
import com.vidyasetu.auth.service.AuthExceptions.InvalidRefreshTokenException;
import com.vidyasetu.auth.service.AuthExceptions.InvalidRegistrationException;
import com.vidyasetu.auth.service.ResendEmailService.EmailDeliveryException;
import com.vidyasetu.cloudflare.D1ApiException;

@RestControllerAdvice
public class AuthExceptionHandler {
	private static final Logger logger = LoggerFactory.getLogger(AuthExceptionHandler.class);

	@ExceptionHandler(MethodArgumentNotValidException.class)
	@ResponseStatus(HttpStatus.BAD_REQUEST)
	public ApiErrorResponse handleValidation(MethodArgumentNotValidException exception) {
		Map<String, String> fields = new LinkedHashMap<>();
		for (FieldError error : exception.getBindingResult().getFieldErrors()) {
			fields.putIfAbsent(error.getField(), error.getDefaultMessage());
		}
		return new ApiErrorResponse("Request validation failed.", fields);
	}

	@ExceptionHandler(HttpMessageNotReadableException.class)
	@ResponseStatus(HttpStatus.BAD_REQUEST)
	public ApiErrorResponse handleUnreadableBody(HttpMessageNotReadableException exception) {
		Throwable cause = exception.getMostSpecificCause();
		logger.warn("Could not deserialize request body; cause type: {}",
				cause.getClass().getSimpleName());
		return new ApiErrorResponse("Request body must be valid JSON.");
	}

	@ExceptionHandler(InvalidRegistrationException.class)
	@ResponseStatus(HttpStatus.BAD_REQUEST)
	public ApiErrorResponse handleInvalidRegistration(InvalidRegistrationException exception) {
		return new ApiErrorResponse(exception.getMessage());
	}

	@ExceptionHandler(AccountNotFoundException.class)
	@ResponseStatus(HttpStatus.NOT_FOUND)
	public ApiErrorResponse handleAccountNotFound(AccountNotFoundException exception) {
		return new ApiErrorResponse(exception.getMessage());
	}

	@ExceptionHandler(DuplicateEmailException.class)
	public ResponseEntity<Void> handleDuplicateEmail(DuplicateEmailException exception) {
		return ResponseEntity.ok().build();
	}

	@ExceptionHandler(InvalidCredentialsException.class)
	@ResponseStatus(HttpStatus.UNAUTHORIZED)
	public ApiErrorResponse handleInvalidCredentials(InvalidCredentialsException exception) {
		return new ApiErrorResponse(exception.getMessage());
	}

	@ExceptionHandler(InvalidRefreshTokenException.class)
	@ResponseStatus(HttpStatus.UNAUTHORIZED)
	public ApiErrorResponse handleInvalidRefreshToken(InvalidRefreshTokenException exception) {
		return new ApiErrorResponse(exception.getMessage());
	}

	@ExceptionHandler({D1ApiException.class, RestClientException.class})
	@ResponseStatus(HttpStatus.BAD_GATEWAY)
	public ApiErrorResponse handleDatabaseFailure() {
		return new ApiErrorResponse("The account database is currently unavailable.");
	}

	@ExceptionHandler(EmailDeliveryException.class)
	@ResponseStatus(HttpStatus.BAD_GATEWAY)
	public ApiErrorResponse handleEmailDeliveryFailure() {
		return new ApiErrorResponse("The verification email could not be sent. Please try again.");
	}
}
