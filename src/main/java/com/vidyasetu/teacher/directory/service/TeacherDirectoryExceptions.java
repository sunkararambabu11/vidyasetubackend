package com.vidyasetu.teacher.directory.service;

public final class TeacherDirectoryExceptions {
	private TeacherDirectoryExceptions() {
	}

	public static class TeacherDirectoryProfileNotFoundException extends RuntimeException {
		public TeacherDirectoryProfileNotFoundException() {
			super("Approved teacher profile was not found.");
		}
	}
}
