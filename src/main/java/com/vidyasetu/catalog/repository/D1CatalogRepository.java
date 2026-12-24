package com.vidyasetu.catalog.repository;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Repository;

import com.vidyasetu.catalog.model.CatalogCategory;
import com.vidyasetu.catalog.model.CatalogSubcategory;
import com.vidyasetu.cloudflare.CloudflareD1Client;

import tools.jackson.databind.JsonNode;

@Repository
public class D1CatalogRepository implements CatalogRepository {
	private static final String CATEGORY_COLUMNS =
			"id, code, name, description, is_active, created_at, updated_at";
	private static final String SUBCATEGORY_COLUMNS =
			"id, category_id, code, name, description, is_active, created_at, updated_at";

	private final CloudflareD1Client d1Client;

	public D1CatalogRepository(CloudflareD1Client d1Client) {
		this.d1Client = d1Client;
	}

	@Override
	public List<CatalogCategory> findActiveCategories() {
		return d1Client.queryRows(
				"SELECT " + CATEGORY_COLUMNS
						+ " FROM categories WHERE is_active = 1 ORDER BY CASE code"
						+ " WHEN 'SCHOOL' THEN 1"
						+ " WHEN 'JOB_PREPARATION' THEN 2"
						+ " WHEN 'SPORTS' THEN 3"
						+ " ELSE 4 END, name COLLATE NOCASE",
				List.of()).stream()
				.map(this::toCategory)
				.toList();
	}

	@Override
	public List<CatalogSubcategory> findActiveSubcategories(String categoryId) {
		return d1Client.queryRows(
				"SELECT s." + SUBCATEGORY_COLUMNS.replace(", ", ", s.")
						+ " FROM subcategories s JOIN categories c ON c.id = s.category_id"
						+ " WHERE s.category_id = ? AND s.is_active = 1 AND c.is_active = 1"
						+ " ORDER BY CASE WHEN s.code LIKE 'CLASS_%'"
						+ " THEN CAST(substr(s.code, 7) AS INTEGER) ELSE 999 END,"
						+ " s.name COLLATE NOCASE",
				List.of(categoryId)).stream()
				.map(this::toSubcategory)
				.toList();
	}

	@Override
	public Optional<CatalogCategory> findCategoryById(String id) {
		return d1Client.queryRows(
				"SELECT " + CATEGORY_COLUMNS + " FROM categories WHERE id = ? LIMIT 1",
				List.of(id)).stream()
				.findFirst()
				.map(this::toCategory);
	}

	@Override
	public Optional<CatalogSubcategory> findSubcategoryById(String id) {
		return d1Client.queryRows(
				"SELECT " + SUBCATEGORY_COLUMNS + " FROM subcategories WHERE id = ? LIMIT 1",
				List.of(id)).stream()
				.findFirst()
				.map(this::toSubcategory);
	}

	@Override
	public boolean insertCategory(CatalogCategory category) {
		return d1Client.changes(
				"INSERT INTO categories (id, code, name, description, is_active) "
						+ "VALUES (?, ?, ?, ?, ?) ON CONFLICT(code) DO NOTHING",
				Arrays.<Object>asList(
						category.id(),
						category.code(),
						category.name(),
						category.description(),
						category.active() ? 1 : 0)) == 1;
	}

	@Override
	public boolean updateCategory(CatalogCategory category) {
		return d1Client.changes(
				"UPDATE categories SET code = ?, name = ?, description = ?,"
						+ " updated_at = strftime('%Y-%m-%dT%H:%M:%fZ', 'now')"
						+ " WHERE id = ? AND NOT EXISTS ("
						+ "SELECT 1 FROM categories WHERE code = ? AND id <> ?)",
				Arrays.<Object>asList(
						category.code(),
						category.name(),
						category.description(),
						category.id(),
						category.code(),
						category.id())) == 1;
	}

	@Override
	public boolean setCategoryActive(String id, boolean active) {
		return d1Client.changes(
				"UPDATE categories SET is_active = ?,"
						+ " updated_at = strftime('%Y-%m-%dT%H:%M:%fZ', 'now') WHERE id = ?",
				List.of(active ? 1 : 0, id)) == 1;
	}

	@Override
	public boolean insertSubcategory(CatalogSubcategory subcategory) {
		return d1Client.changes(
				"INSERT INTO subcategories (id, category_id, code, name, description, is_active) "
						+ "VALUES (?, ?, ?, ?, ?, ?) "
						+ "ON CONFLICT(category_id, code) DO NOTHING",
				Arrays.<Object>asList(
						subcategory.id(),
						subcategory.categoryId(),
						subcategory.code(),
						subcategory.name(),
						subcategory.description(),
						subcategory.active() ? 1 : 0)) == 1;
	}

	@Override
	public boolean updateSubcategory(CatalogSubcategory subcategory) {
		return d1Client.changes(
				"UPDATE subcategories SET category_id = ?, code = ?, name = ?, description = ?,"
						+ " updated_at = strftime('%Y-%m-%dT%H:%M:%fZ', 'now')"
						+ " WHERE id = ? AND NOT EXISTS ("
						+ "SELECT 1 FROM subcategories"
						+ " WHERE category_id = ? AND code = ? AND id <> ?)",
				Arrays.<Object>asList(
						subcategory.categoryId(),
						subcategory.code(),
						subcategory.name(),
						subcategory.description(),
						subcategory.id(),
						subcategory.categoryId(),
						subcategory.code(),
						subcategory.id())) == 1;
	}

	@Override
	public boolean setSubcategoryActive(String id, boolean active) {
		return d1Client.changes(
				"UPDATE subcategories SET is_active = ?,"
						+ " updated_at = strftime('%Y-%m-%dT%H:%M:%fZ', 'now') WHERE id = ?",
				List.of(active ? 1 : 0, id)) == 1;
	}

	private CatalogCategory toCategory(JsonNode row) {
		return new CatalogCategory(
				requiredText(row, "id"),
				requiredText(row, "code"),
				requiredText(row, "name"),
				optionalText(row, "description"),
				requiredActive(row),
				requiredText(row, "created_at"),
				requiredText(row, "updated_at"));
	}

	private CatalogSubcategory toSubcategory(JsonNode row) {
		return new CatalogSubcategory(
				requiredText(row, "id"),
				requiredText(row, "category_id"),
				requiredText(row, "code"),
				requiredText(row, "name"),
				optionalText(row, "description"),
				requiredActive(row),
				requiredText(row, "created_at"),
				requiredText(row, "updated_at"));
	}

	private String requiredText(JsonNode row, String name) {
		String value = optionalText(row, name);
		if (value == null) {
			throw new IllegalStateException("Cloudflare D1 catalog row is missing " + name + ".");
		}
		return value;
	}

	private String optionalText(JsonNode row, String name) {
		JsonNode value = row.get(name);
		return value == null || value.isNull() ? null : value.asText();
	}

	private boolean requiredActive(JsonNode row) {
		JsonNode value = row.get("is_active");
		if (value == null || value.isNull() || !value.canConvertToInt()) {
			throw new IllegalStateException("Cloudflare D1 catalog row is missing is_active.");
		}
		return value.asInt() == 1;
	}
}
