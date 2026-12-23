package com.mapmeet.api.domain.place.api;

import com.mapmeet.api.domain.place.domain.Place;

/** 검색한 장소 하나. JTS Point는 x = 경도, y = 위도 */
public record PlaceSearchResponse(Long placeId, String name, String roadAddress, String jibunAddress, double latitude,
		double longitude) {

	static PlaceSearchResponse from(Place place) {
		return new PlaceSearchResponse(place.getId(), place.getName(), place.getRoadAddress(), place.getJibunAddress(),
				place.getLocation().getY(), place.getLocation().getX());
	}

}
