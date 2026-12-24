package com.mapmeet.api.domain.meeting.domain;

import java.time.LocalDateTime;

import lombok.Getter;

/** 장소의 모임 목록 한 줄 (조회 결과 모양) */
@Getter
public class PlaceMeetingRow {

	private final Long id;

	private final String title;

	private final String categoryCode;

	private final String categoryName;

	private final LocalDateTime meetAt;

	/** null이면 정원 제한 없음 */
	private final Integer capacity;

	private final Integer approvedCount;

	private final String status;

	private final LocalDateTime cancelDeadlineAt;

	public PlaceMeetingRow(Long id, String title, String categoryCode, String categoryName, LocalDateTime meetAt,
			Integer capacity, Integer approvedCount, MeetingStatus status, LocalDateTime cancelDeadlineAt) {
		this.id = id;
		this.title = title;
		this.categoryCode = categoryCode;
		this.categoryName = categoryName;
		this.meetAt = meetAt;
		this.capacity = capacity;
		this.approvedCount = approvedCount;
		this.status = status.name();
		this.cancelDeadlineAt = cancelDeadlineAt;
	}

}
