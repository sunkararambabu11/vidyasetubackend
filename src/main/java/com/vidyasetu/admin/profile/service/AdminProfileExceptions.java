package com.vidyasetu.admin.profile.service;

public final class AdminProfileExceptions {
	private AdminProfileExceptions() {
	}

	public static class AdminProfileNotFoundException extends RuntimeException {
		public AdminProfileNotFoundException() {
			super("Profile was not found.");
		}
	}

	public static class AdminProfileConflictException extends RuntimeException {
		public AdminProfileConflictException(String message) {
			super(message);
		}
	}

	public static class InvalidAdminProfileReviewException extends RuntimeException {
		public InvalidAdminProfileReviewException(String message) {
			super(message);
		}
	}
}
