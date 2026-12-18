package com.mapmeet.api.domain.category.api;

import java.util.List;

import com.mapmeet.api.domain.category.domain.Category;
import com.mapmeet.api.domain.category.repository.CategoryQueryRepository;
import lombok.RequiredArgsConstructor;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/categories")
@RequiredArgsConstructor
public class CategoryController {

	private final CategoryQueryRepository categoryQueryRepository;

	public record CategoryResponse(Long id, String code, String name) {
		static CategoryResponse from(Category category) {
			return new CategoryResponse(category.getId(), category.getCode(), category.getName());
		}
	}

	@GetMapping
	@Transactional(readOnly = true)
	public List<CategoryResponse> list() {
		return categoryQueryRepository.findActiveRoots().stream().map(CategoryResponse::from).toList();
	}

}
