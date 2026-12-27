package com.mapmeet.api.domain.meeting.domain;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 지도 핀 하나: 장소와 그 장소에서 보이는 모임 수 (조회 결과 모양) */
@Getter
@RequiredArgsConstructor
public class PlacePinRow {

	private final Long placeId;

	private final String name;

	private final Double latitude;

	private final Double longitude;

	private final Long meetingCount;

}
