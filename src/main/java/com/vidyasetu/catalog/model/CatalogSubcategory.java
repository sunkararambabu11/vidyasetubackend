package com.vidyasetu.catalog.model;

public record CatalogSubcategory(
		String id,
		String categoryId,
		String code,
		String name,
		String description,
		boolean active,
		String createdAt,
		String updatedAt) {
}
