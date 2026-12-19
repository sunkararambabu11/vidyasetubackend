package com.vidyasetu.student.service;

public final class StudentProfileExceptions {
	private StudentProfileExceptions() {
	}

	public static class StudentProfileNotFoundException extends RuntimeException {
		public StudentProfileNotFoundException() {
			super("Student profile not found.");
		}

		public StudentProfileNotFoundException(String message) {
			super(message);
		}
	}

	public static class StudentProfileConflictException extends RuntimeException {
		public StudentProfileConflictException(String message) {
			super(message);
		}
	}

	public static class InvalidStudentProfileException extends RuntimeException {
		public InvalidStudentProfileException(String message) {
			super(message);
		}
	}
}
