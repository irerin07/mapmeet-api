package com.mapmeet.api.domain.category.repository;

import java.util.Optional;

import com.mapmeet.api.domain.category.domain.Category;

import org.springframework.data.jpa.repository.JpaRepository;

public interface CategoryRepository extends JpaRepository<Category, Long> {

	/** 사용 중인 카테고리 */
	Optional<Category> findByIdAndActiveTrue(Long id);

}
