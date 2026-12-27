package com.mapmeet.api.domain.category.repository;

import static com.mapmeet.api.domain.category.domain.QCategory.category;

import java.util.List;

import com.mapmeet.api.domain.category.domain.Category;
import com.querydsl.jpa.impl.JPAQueryFactory;
import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class CategoryQueryRepository {

	private final JPAQueryFactory queryFactory;

	/** 사용 중인 최상위 카테고리를 정렬 순서대로 */
	public List<Category> findActiveRoots() {
		return queryFactory.selectFrom(category)
			.where(category.active.isTrue(), category.parent.isNull())
			.orderBy(category.sortOrder.asc())
			.fetch();
	}

}
