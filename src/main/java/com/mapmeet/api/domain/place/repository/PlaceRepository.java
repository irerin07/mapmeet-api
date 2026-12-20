package com.mapmeet.api.domain.place.repository;

import com.mapmeet.api.domain.place.domain.Place;

import org.springframework.data.jpa.repository.JpaRepository;

public interface PlaceRepository extends JpaRepository<Place, Long> {

}
