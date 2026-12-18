package com.mapmeet.api.domain.category.application;

import java.util.List;

import com.mapmeet.api.domain.category.domain.Category;
import com.mapmeet.api.domain.category.repository.CategoryQueryRepository;
import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 카테고리 조회 */
@Service
@RequiredArgsConstructor
public class CategoryService {

	private final CategoryQueryRepository categoryQueryRepository;

	/** 사용 중인 최상위 카테고리를 정렬 순서대로 */
	@Transactional(readOnly = true)
	public List<Category> findActiveRoots() {
		return this.categoryQueryRepository.findActiveRoots();
	}

}
