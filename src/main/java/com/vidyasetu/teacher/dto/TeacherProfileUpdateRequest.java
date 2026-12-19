package com.vidyasetu.teacher.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record TeacherProfileUpdateRequest(
		@NotNull @Positive Integer expectedVersion,
		@NotNull @Valid TeacherProfileRequest profile) {
}
