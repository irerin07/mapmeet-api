package com.mapmeet.api.domain.meeting.api;

import com.mapmeet.api.domain.meeting.domain.PlacePinRow;

/** 지도 핀 하나: 장소와 그 장소에서 보이는 모임 수 */
public record PlacePinResponse(Long placeId, String name, Double latitude, Double longitude, Long meetingCount) {

	static PlacePinResponse from(PlacePinRow row) {
		return new PlacePinResponse(row.getPlaceId(), row.getName(), row.getLatitude(), row.getLongitude(),
				row.getMeetingCount());
	}

}
