package com.mapmeet.api.domain.meeting.api;

import com.mapmeet.api.domain.meeting.domain.RegionPinRow;

/** 축소한 지도의 시군구 묶음 하나. 위치는 시군구의 고정 대표 위치 (없으면 모임이 있는 장소들의 평균 위치) */
public record RegionPinResponse(String districtCode, String provinceName, String name, Double latitude,
		Double longitude, Long meetingCount) {

	static RegionPinResponse from(RegionPinRow row) {
		return new RegionPinResponse(row.getDistrictCode(), row.getProvinceName(), row.getName(), row.getLatitude(),
				row.getLongitude(), row.getMeetingCount());
	}

}
