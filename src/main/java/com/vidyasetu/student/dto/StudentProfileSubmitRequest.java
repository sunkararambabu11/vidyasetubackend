package com.vidyasetu.student.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record StudentProfileSubmitRequest(@NotNull @Positive Integer expectedVersion) {
}
