package com.vidyasetu.announcement.service;

public final class AnnouncementExceptions {
	private AnnouncementExceptions() {
	}

	public static class AnnouncementConflictException extends RuntimeException {
		public AnnouncementConflictException() {
			super("Could not create the announcement.");
		}
	}

	public static class AnnouncementNotFoundException extends RuntimeException {
		public AnnouncementNotFoundException() {
			super("Announcement was not found.");
		}
	}

	public static class AnnouncementWriteException extends RuntimeException {
		public AnnouncementWriteException() {
			super("Announcement was created but could not be retrieved.");
		}
	}
}
