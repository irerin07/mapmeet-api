package com.mapmeet.api.domain.category.api;

import com.mapmeet.api.domain.category.application.CategoryService;
import com.mapmeet.api.global.response.ResourcesResponse;
import lombok.RequiredArgsConstructor;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/categories")
@RequiredArgsConstructor
public class CategoryController {

	private final CategoryService categoryService;

	@GetMapping
	public ResourcesResponse<CategoryResponse> list() {
		return ResourcesResponse
			.of(this.categoryService.findActiveRoots().stream().map(CategoryResponse::from).toList());
	}

}
