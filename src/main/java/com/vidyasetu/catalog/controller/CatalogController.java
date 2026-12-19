package com.vidyasetu.catalog.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.vidyasetu.catalog.dto.ApiResponse;
import com.vidyasetu.catalog.model.CatalogCategory;
import com.vidyasetu.catalog.model.CatalogSubcategory;
import com.vidyasetu.catalog.service.CatalogService;

@RestController
@RequestMapping("/api/v1/catalog")
public class CatalogController {
	private final CatalogService catalogService;

	public CatalogController(CatalogService catalogService) {
		this.catalogService = catalogService;
	}

	@GetMapping("/categories")
	public ApiResponse<List<CatalogCategory>> categories() {
		return ApiResponse.success("Categories retrieved successfully.", catalogService.getCategories());
	}

	@GetMapping("/subcategories")
	public ApiResponse<List<CatalogSubcategory>> subcategories(@RequestParam String categoryId) {
		return ApiResponse.success(
				"Subcategories retrieved successfully.",
				catalogService.getSubcategories(categoryId));
	}
}
