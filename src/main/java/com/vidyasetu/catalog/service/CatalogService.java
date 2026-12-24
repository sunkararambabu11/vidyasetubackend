package com.vidyasetu.catalog.service;

import java.util.List;
import java.util.Locale;

import org.springframework.stereotype.Service;

import com.vidyasetu.catalog.dto.CatalogStatusRequest;
import com.vidyasetu.catalog.dto.CategoryRequest;
import com.vidyasetu.catalog.dto.SubcategoryRequest;
import com.vidyasetu.catalog.model.CatalogCategory;
import com.vidyasetu.catalog.model.CatalogSubcategory;
import com.vidyasetu.catalog.repository.CatalogRepository;
import com.vidyasetu.catalog.service.CatalogExceptions.CatalogConflictException;
import com.vidyasetu.catalog.service.CatalogExceptions.CatalogNotFoundException;
import com.vidyasetu.catalog.service.CatalogExceptions.InvalidCatalogRequestException;

@Service
public class CatalogService {
	private final CatalogRepository catalogRepository;

	public CatalogService(CatalogRepository catalogRepository) {
		this.catalogRepository = catalogRepository;
	}

	public List<CatalogCategory> getCategories() {
		return catalogRepository.findActiveCategories();
	}

	public List<CatalogSubcategory> getSubcategories(String categoryId) {
		if (categoryId == null || categoryId.isBlank()) {
			throw new InvalidCatalogRequestException("categoryId is required.");
		}
		requireCategory(categoryId.trim());
		return catalogRepository.findActiveSubcategories(categoryId.trim());
	}

	public CatalogCategory createCategory(CategoryRequest request) {
		CatalogCategory category = new CatalogCategory(
				null,
				normalizeCode(request.code()),
				normalizeRequired(request.name(), "name"),
				normalizeOptional(request.description()),
				true,
				null,
				null);
		if (!catalogRepository.insertCategory(category)) {
			throw new CatalogConflictException("A category with this code already exists.");
		}
		return catalogRepository.findActiveCategories().stream()
				.filter(c -> c.code().equals(category.code()))
				.findFirst()
				.orElseThrow(() -> new CatalogConflictException(
						"A category with this code already exists."));
	}

	public CatalogCategory updateCategory(String id, CategoryRequest request) {
		CatalogCategory existing = requireCategory(id);
		CatalogCategory updated = new CatalogCategory(
				existing.id(),
				normalizeCode(request.code()),
				normalizeRequired(request.name(), "name"),
				normalizeOptional(request.description()),
				existing.active(),
				existing.createdAt(),
				null);
		if (!catalogRepository.updateCategory(updated)) {
			throw new CatalogConflictException("A category with this code already exists.");
		}
		return categoryById(id);
	}

	public CatalogCategory updateCategoryStatus(String id, CatalogStatusRequest request) {
		boolean active = requiredStatus(request);
		if (!catalogRepository.setCategoryActive(id, active)) {
			throw new CatalogNotFoundException("Category not found.");
		}
		return categoryById(id);
	}

	public CatalogSubcategory createSubcategory(SubcategoryRequest request) {
		String categoryId = normalizeRequired(request.categoryId(), "categoryId");
		requireCategory(categoryId);
		CatalogSubcategory subcategory = new CatalogSubcategory(
				null,
				categoryId,
				normalizeCode(request.code()),
				normalizeRequired(request.name(), "name"),
				normalizeOptional(request.description()),
				true,
				null,
				null);
		if (!catalogRepository.insertSubcategory(subcategory)) {
			throw new CatalogConflictException(
					"A subcategory with this code already exists in the category.");
		}
		return catalogRepository.findActiveSubcategories(categoryId).stream()
				.filter(s -> s.code().equals(subcategory.code()))
				.findFirst()
				.orElseThrow(() -> new CatalogConflictException(
						"A subcategory with this code already exists in the category."));
	}

	public CatalogSubcategory updateSubcategory(String id, SubcategoryRequest request) {
		CatalogSubcategory existing = requireSubcategory(id);
		String categoryId = normalizeRequired(request.categoryId(), "categoryId");
		requireCategory(categoryId);
		CatalogSubcategory updated = new CatalogSubcategory(
				existing.id(),
				categoryId,
				normalizeCode(request.code()),
				normalizeRequired(request.name(), "name"),
				normalizeOptional(request.description()),
				existing.active(),
				existing.createdAt(),
				null);
		if (!catalogRepository.updateSubcategory(updated)) {
			throw new CatalogConflictException(
					"A subcategory with this code already exists in the category.");
		}
		return subcategoryById(id);
	}

	public CatalogSubcategory updateSubcategoryStatus(String id, CatalogStatusRequest request) {
		boolean active = requiredStatus(request);
		if (!catalogRepository.setSubcategoryActive(id, active)) {
			throw new CatalogNotFoundException("Subcategory not found.");
		}
		return subcategoryById(id);
	}

	private CatalogCategory requireCategory(String id) {
		return catalogRepository.findCategoryById(id)
				.orElseThrow(() -> new CatalogNotFoundException("Category not found."));
	}

	private CatalogCategory categoryById(String id) {
		return requireCategory(id);
	}

	private CatalogSubcategory requireSubcategory(String id) {
		if (id == null || id.isBlank()) {
			throw new InvalidCatalogRequestException("Subcategory ID is required.");
		}
		return catalogRepository.findSubcategoryById(id)
				.orElseThrow(() -> new CatalogNotFoundException("Subcategory not found."));
	}

	private CatalogSubcategory subcategoryById(String id) {
		return requireSubcategory(id);
	}

	private boolean requiredStatus(CatalogStatusRequest request) {
		if (request == null || request.active() == null) {
			throw new InvalidCatalogRequestException("active is required.");
		}
		return request.active();
	}

	private String normalizeCode(String value) {
		return normalizeRequired(value, "code").toUpperCase(Locale.ROOT);
	}

	private String normalizeRequired(String value, String field) {
		if (value == null || value.isBlank()) {
			throw new InvalidCatalogRequestException(field + " is required.");
		}
		return value.trim();
	}

	private String normalizeOptional(String value) {
		if (value == null || value.isBlank()) {
			return null;
		}
		return value.trim();
	}
}
