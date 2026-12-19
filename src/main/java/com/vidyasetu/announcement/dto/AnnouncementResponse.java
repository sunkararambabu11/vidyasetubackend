package com.vidyasetu.announcement.dto;

public record AnnouncementResponse(
		String announcementId,
		String description,
		String createdAt) {
}
