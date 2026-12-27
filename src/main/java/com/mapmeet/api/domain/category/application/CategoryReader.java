package com.mapmeet.api.domain.category.application;

import com.mapmeet.api.domain.category.domain.Category;
import com.mapmeet.api.domain.category.repository.CategoryRepository;
import com.mapmeet.api.global.error.ApiException;
import com.mapmeet.api.global.error.ErrorCode;
import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Component;

/** 다른 도메인이 카테고리를 얻는 입구. "쓸 수 있는 카테고리"의 판단을 여기에 둔다. 부르는 쪽 트랜잭션에 참여한다 */
@Component
@RequiredArgsConstructor
public class CategoryReader {

	private final CategoryRepository categoryRepository;

	/** 쓸 수 있는 카테고리. 없거나 쓰지 않는 카테고리면 404 {@code CATEGORY_NOT_FOUND} */
	public Category getActive(long categoryId) {
		return this.categoryRepository.findByIdAndActiveTrue(categoryId)
			.orElseThrow(() -> new ApiException(ErrorCode.CATEGORY_NOT_FOUND));
	}

}
