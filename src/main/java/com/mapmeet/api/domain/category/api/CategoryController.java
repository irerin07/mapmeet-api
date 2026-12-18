package com.mapmeet.api.domain.category.api;

import java.util.List;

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

	@GetMapping
	@Transactional(readOnly = true)
	public List<CategoryResponse> list() {
		return this.categoryQueryRepository.findActiveRoots().stream().map(CategoryResponse::from).toList();
	}

}
