package com.vidyasetu.catalog.repository;

import java.util.List;
import java.util.Optional;

import com.vidyasetu.catalog.model.CatalogCategory;
import com.vidyasetu.catalog.model.CatalogSubcategory;

public interface CatalogRepository {
	List<CatalogCategory> findActiveCategories();

	List<CatalogSubcategory> findActiveSubcategories(String categoryId);

	Optional<CatalogCategory> findCategoryById(String id);

	Optional<CatalogSubcategory> findSubcategoryById(String id);

	boolean insertCategory(CatalogCategory category);

	boolean updateCategory(CatalogCategory category);

	boolean setCategoryActive(String id, boolean active);

	boolean insertSubcategory(CatalogSubcategory subcategory);

	boolean updateSubcategory(CatalogSubcategory subcategory);

	boolean setSubcategoryActive(String id, boolean active);
}
