package com.vidyasetu.catalog.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.vidyasetu.catalog.dto.ApiResponse;
import com.vidyasetu.catalog.dto.CatalogStatusRequest;
import com.vidyasetu.catalog.dto.CategoryRequest;
import com.vidyasetu.catalog.dto.SubcategoryRequest;
import com.vidyasetu.catalog.model.CatalogCategory;
import com.vidyasetu.catalog.model.CatalogSubcategory;
import com.vidyasetu.catalog.service.CatalogService;

import jakarta.validation.Valid;

@Validated
@RestController
@RequestMapping("/api/v1/admin/catalog")
public class AdminCatalogController {
	private final CatalogService catalogService;

	public AdminCatalogController(CatalogService catalogService) {
		this.catalogService = catalogService;
	}

	@PostMapping("/categories")
	public ResponseEntity<ApiResponse<CatalogCategory>> createCategory(
			@Valid @RequestBody CategoryRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED).body(
				ApiResponse.success("Category created successfully.", catalogService.createCategory(request)));
	}

	@PutMapping("/categories/{id}")
	public ApiResponse<CatalogCategory> updateCategory(
			@PathVariable String id,
			@Valid @RequestBody CategoryRequest request) {
		return ApiResponse.success("Category updated successfully.", catalogService.updateCategory(id, request));
	}

	@PatchMapping("/categories/{id}/status")
	public ApiResponse<CatalogCategory> updateCategoryStatus(
			@PathVariable String id,
			@Valid @RequestBody CatalogStatusRequest request) {
		return ApiResponse.success(
				"Category status updated successfully.",
				catalogService.updateCategoryStatus(id, request));
	}

	@PostMapping("/subcategories")
	public ResponseEntity<ApiResponse<CatalogSubcategory>> createSubcategory(
			@Valid @RequestBody SubcategoryRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED).body(
				ApiResponse.success(
						"Subcategory created successfully.",
						catalogService.createSubcategory(request)));
	}

	@PutMapping("/subcategories/{id}")
	public ApiResponse<CatalogSubcategory> updateSubcategory(
			@PathVariable String id,
			@Valid @RequestBody SubcategoryRequest request) {
		return ApiResponse.success(
				"Subcategory updated successfully.",
				catalogService.updateSubcategory(id, request));
	}

	@PatchMapping("/subcategories/{id}/status")
	public ApiResponse<CatalogSubcategory> updateSubcategoryStatus(
			@PathVariable String id,
			@Valid @RequestBody CatalogStatusRequest request) {
		return ApiResponse.success(
				"Subcategory status updated successfully.",
				catalogService.updateSubcategoryStatus(id, request));
	}
}
