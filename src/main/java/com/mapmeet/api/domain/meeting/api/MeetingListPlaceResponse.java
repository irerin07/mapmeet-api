package com.mapmeet.api.domain.meeting.api;

import com.mapmeet.api.domain.meeting.domain.MeetingListRow;

/** 전체 모임 목록에 붙는 장소. 장소의 시군구를 모르면 시도·시군구 이름이 null */
public record MeetingListPlaceResponse(Long placeId, String name, String provinceName, String districtName) {

	static MeetingListPlaceResponse from(MeetingListRow row) {
		return new MeetingListPlaceResponse(row.getPlaceId(), row.getPlaceName(), row.getProvinceName(),
				row.getDistrictName());
	}

}
