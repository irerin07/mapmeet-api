package com.mapmeet.api.domain.category.repository;

import com.mapmeet.api.domain.category.domain.Category;

import org.springframework.data.jpa.repository.JpaRepository;

public interface CategoryRepository extends JpaRepository<Category, Long> {

}
