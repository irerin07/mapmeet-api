package com.mapmeet.api.domain.place.repository;

import java.util.Optional;

import com.mapmeet.api.domain.place.domain.Place;

import org.springframework.data.jpa.repository.JpaRepository;

public interface PlaceRepository extends JpaRepository<Place, Long> {

	/** 검색·지도에 보이는 장소. 재적재 때 원본에서 사라져 숨긴 장소(active = false)는 찾지 않는다 */
	Optional<Place> findByIdAndActiveTrue(Long id);

}
