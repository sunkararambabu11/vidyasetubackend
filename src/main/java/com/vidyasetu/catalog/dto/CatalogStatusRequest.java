package com.vidyasetu.catalog.dto;

import jakarta.validation.constraints.NotNull;

public record CatalogStatusRequest(@NotNull Boolean active) {
}
