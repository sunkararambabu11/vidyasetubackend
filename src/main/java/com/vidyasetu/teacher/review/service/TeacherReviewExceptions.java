package com.vidyasetu.teacher.review.service;

public final class TeacherReviewExceptions {
	private TeacherReviewExceptions() {
	}

	public static class TeacherReviewConflictException extends RuntimeException {
		public TeacherReviewConflictException(String message) {
			super(message);
		}
	}

	public static class TeacherReviewNotFoundException extends RuntimeException {
		public TeacherReviewNotFoundException() {
			super("Your review for this teacher was not found.");
		}
	}
}
