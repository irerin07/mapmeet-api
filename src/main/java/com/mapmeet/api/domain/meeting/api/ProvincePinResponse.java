package com.mapmeet.api.domain.meeting.api;

import com.mapmeet.api.domain.meeting.domain.ProvincePinRow;

/** 넓게 축소한 지도의 시도 묶음 하나. 위치는 시도의 고정 대표 위치 */
public record ProvincePinResponse(String provinceCode, String name, String shortName, Double latitude, Double longitude,
		Long meetingCount) {

	static ProvincePinResponse from(ProvincePinRow row) {
		return new ProvincePinResponse(row.getProvinceCode(), row.getName(), row.getShortName(), row.getLatitude(),
				row.getLongitude(), row.getMeetingCount());
	}

}
