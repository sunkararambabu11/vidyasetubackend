package com.vidyasetu.catalog.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.vidyasetu.catalog.dto.CategoryRequest;
import com.vidyasetu.catalog.dto.CatalogStatusRequest;
import com.vidyasetu.catalog.dto.SubcategoryRequest;
import com.vidyasetu.catalog.model.CatalogCategory;
import com.vidyasetu.catalog.model.CatalogSubcategory;
import com.vidyasetu.catalog.repository.CatalogRepository;
import com.vidyasetu.catalog.service.CatalogExceptions.CatalogConflictException;
import com.vidyasetu.catalog.service.CatalogExceptions.CatalogNotFoundException;

class CatalogServiceTests {
	private final InMemoryCatalogRepository repository = new InMemoryCatalogRepository();
	private final CatalogService catalogService = new CatalogService(repository);

	@Test
	void createsCategoryWithNormalizedCodeAndName() {
		CatalogCategory created = catalogService.createCategory(
				new CategoryRequest("job_prep", " Job Preparation ", " Exam coaching "));

		assertEquals("JOB_PREP", created.code());
		assertEquals("Job Preparation", created.name());
		assertEquals("Exam coaching", created.description());
		assertTrue(created.active());
		assertTrue(repository.findCategoryById(created.id()).isPresent());
	}

	@Test
	void rejectsDuplicateCategoryCode() {
		catalogService.createCategory(new CategoryRequest("SCHOOL", "School", null));

		assertThrows(CatalogConflictException.class,
				() -> catalogService.createCategory(new CategoryRequest("school", "Another School", null)));
		assertEquals(1, repository.categories.size());
	}

	@Test
	void requiresAnExistingParentCategoryForSubcategoryCreation() {
		assertThrows(CatalogNotFoundException.class, () -> catalogService.createSubcategory(
				new SubcategoryRequest("missing", "CLASS_4", "Class 4", null)));
		assertTrue(repository.subcategories.isEmpty());
	}

	@Test
	void updatesAndDeactivatesCatalogEntriesWithoutDeletingThem() {
		CatalogCategory category = catalogService.createCategory(
				new CategoryRequest("SCHOOL", "School", null));
		CatalogCategory updated = catalogService.updateCategory(
				category.id(), new CategoryRequest("SCHOOL", "Schooling", "School options"));

		assertEquals("Schooling", updated.name());
		catalogService.updateCategoryStatus(category.id(), new CatalogStatusRequest(false));

		assertFalse(repository.findCategoryById(category.id()).orElseThrow().active());
	}

	@Test
	void rejectsUpdatesForUnknownCatalogEntries() {
		assertThrows(CatalogNotFoundException.class,
				() -> catalogService.updateCategory(
						"missing", new CategoryRequest("SCHOOL", "School", null)));
	}

	private static class InMemoryCatalogRepository implements CatalogRepository {
		private final Map<String, CatalogCategory> categories = new LinkedHashMap<>();
		private final Map<String, CatalogSubcategory> subcategories = new LinkedHashMap<>();

		@Override
		public List<CatalogCategory> findActiveCategories() {
			return categories.values().stream().filter(CatalogCategory::active).toList();
		}

		@Override
		public List<CatalogSubcategory> findActiveSubcategories(String categoryId) {
			CatalogCategory category = categories.get(categoryId);
			if (category == null || !category.active()) {
				return List.of();
			}
			return subcategories.values().stream()
					.filter(subcategory -> subcategory.categoryId().equals(categoryId) && subcategory.active())
					.toList();
		}

		@Override
		public Optional<CatalogCategory> findCategoryById(String id) {
			return Optional.ofNullable(categories.get(id));
		}

		@Override
		public Optional<CatalogSubcategory> findSubcategoryById(String id) {
			return Optional.ofNullable(subcategories.get(id));
		}

		@Override
		public boolean insertCategory(CatalogCategory category) {
			if (categories.values().stream().anyMatch(existing -> existing.code().equals(category.code()))) {
				return false;
			}
			categories.put(category.id(), category);
			return true;
		}

		@Override
		public boolean updateCategory(CatalogCategory category) {
			if (!categories.containsKey(category.id())
					|| categories.values().stream()
							.anyMatch(existing -> !existing.id().equals(category.id())
									&& existing.code().equals(category.code()))) {
				return false;
			}
			categories.put(category.id(), category);
			return true;
		}

		@Override
		public boolean setCategoryActive(String id, boolean active) {
			CatalogCategory existing = categories.get(id);
			if (existing == null) {
				return false;
			}
			categories.put(id, new CatalogCategory(
					existing.id(), existing.code(), existing.name(), existing.description(),
					active, existing.createdAt(), existing.updatedAt()));
			return true;
		}

		@Override
		public boolean insertSubcategory(CatalogSubcategory subcategory) {
			if (subcategories.values().stream().anyMatch(existing ->
					existing.categoryId().equals(subcategory.categoryId())
							&& existing.code().equals(subcategory.code()))) {
				return false;
			}
			subcategories.put(subcategory.id(), subcategory);
			return true;
		}

		@Override
		public boolean updateSubcategory(CatalogSubcategory subcategory) {
			if (!subcategories.containsKey(subcategory.id())
					|| subcategories.values().stream().anyMatch(existing ->
							!existing.id().equals(subcategory.id())
									&& existing.categoryId().equals(subcategory.categoryId())
									&& existing.code().equals(subcategory.code()))) {
				return false;
			}
			subcategories.put(subcategory.id(), subcategory);
			return true;
		}

		@Override
		public boolean setSubcategoryActive(String id, boolean active) {
			CatalogSubcategory existing = subcategories.get(id);
			if (existing == null) {
				return false;
			}
			subcategories.put(id, new CatalogSubcategory(
					existing.id(), existing.categoryId(), existing.code(), existing.name(),
					existing.description(), active, existing.createdAt(), existing.updatedAt()));
			return true;
		}
	}
}
