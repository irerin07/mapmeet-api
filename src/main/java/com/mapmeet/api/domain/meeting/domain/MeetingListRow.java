package com.mapmeet.api.domain.meeting.domain;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 전체 모임 목록 한 줄: 모임과 그 모임이 열리는 장소·지역 (조회 결과 모양) */
@Getter
@RequiredArgsConstructor
public class MeetingListRow {

	private final PlaceMeetingRow meeting;

	private final Long placeId;

	private final String placeName;

	/** 장소의 시군구를 모르거나 폐지된 옛 코드면 시도·시군구 이름이 모두 null */
	private final String provinceName;

	private final String districtName;

}
