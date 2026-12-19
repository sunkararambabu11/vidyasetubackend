package com.vidyasetu.announcement.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AnnouncementRequest(
		@NotBlank @Size(max = 5000) String description) {
}
