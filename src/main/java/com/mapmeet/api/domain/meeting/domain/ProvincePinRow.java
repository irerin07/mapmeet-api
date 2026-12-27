package com.mapmeet.api.domain.meeting.domain;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 넓게 축소한 지도의 시도 묶음 하나 (조회 결과 모양) */
@Getter
@RequiredArgsConstructor
public class ProvincePinRow {

	private final String provinceCode;

	private final String name;

	private final String shortName;

	private final Double latitude;

	private final Double longitude;

	private final Long meetingCount;

}
