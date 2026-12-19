package com.vidyasetu.catalog.model;

public record CatalogCategory(
		String id,
		String code,
		String name,
		String description,
		boolean active,
		String createdAt,
		String updatedAt) {
}
