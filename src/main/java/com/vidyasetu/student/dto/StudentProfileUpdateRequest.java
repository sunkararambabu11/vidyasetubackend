package com.vidyasetu.student.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record StudentProfileUpdateRequest(
		@NotNull @Positive Integer expectedVersion,
		@NotNull @Valid StudentProfileRequest profile) {
}
