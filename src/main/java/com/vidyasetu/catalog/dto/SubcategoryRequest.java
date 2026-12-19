package com.vidyasetu.catalog.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record SubcategoryRequest(
		@NotBlank String categoryId,
		@NotBlank
		@Size(max = 50)
		@Pattern(regexp = "[A-Za-z0-9][A-Za-z0-9_-]*")
		String code,
		@NotBlank @Size(max = 120) String name,
		@Size(max = 1000) String description) {
}
