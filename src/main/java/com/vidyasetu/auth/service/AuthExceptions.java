package com.vidyasetu.auth.service;

public final class AuthExceptions {
	private AuthExceptions() {
	}

	public static class DuplicateEmailException extends RuntimeException {
		public DuplicateEmailException() {
			super("An account with this email already exists.");
		}
	}

	public static class InvalidCredentialsException extends RuntimeException {
		public InvalidCredentialsException() {
			super("Email or password is incorrect.");
		}
	}

	public static class AccountNotFoundException extends RuntimeException {
		public AccountNotFoundException() {
			super("User account was not found.");
		}
	}

	public static class InvalidRefreshTokenException extends RuntimeException {
		public InvalidRefreshTokenException() {
			super("Refresh token is invalid or expired.");
		}
	}

	public static class InvalidRegistrationException extends RuntimeException {
		public InvalidRegistrationException(String message) {
			super(message);
		}
	}
}
