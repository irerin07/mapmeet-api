package com.mapmeet.api.domain.category.api;

import com.mapmeet.api.domain.category.domain.Category;

/** 카테고리 목록 항목 */
public record CategoryResponse(Long id, String code, String name) {

	static CategoryResponse from(Category category) {
		return new CategoryResponse(category.getId(), category.getCode(), category.getName());
	}

}
