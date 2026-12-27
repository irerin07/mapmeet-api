package com.mapmeet.api.domain.meeting.domain;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 축소한 지도의 시군구 묶음 하나 (조회 결과 모양) */
@Getter
@RequiredArgsConstructor
public class RegionPinRow {

	private final String districtCode;

	private final String provinceName;

	private final String name;

	private final Double latitude;

	private final Double longitude;

	private final Long meetingCount;

}
