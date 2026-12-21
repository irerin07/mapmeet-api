package com.mapmeet.api.domain.meeting.api;

import com.mapmeet.api.domain.place.domain.Place;

/** 모임 상세에 붙는 장소. JTS Point는 x = 경도, y = 위도 */
public record MeetingPlaceResponse(Long placeId, String name, String roadAddress, double latitude, double longitude) {

	static MeetingPlaceResponse from(Place place) {
		return new MeetingPlaceResponse(place.getId(), place.getName(), place.getRoadAddress(),
				place.getLocation().getY(), place.getLocation().getX());
	}

}
