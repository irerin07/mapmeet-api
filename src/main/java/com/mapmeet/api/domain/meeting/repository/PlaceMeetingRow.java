package com.mapmeet.api.domain.meeting.repository;

import java.time.LocalDateTime;

/** 장소의 모임 목록 한 줄 */
public interface PlaceMeetingRow {

	Long getId();

	String getTitle();

	String getCategoryCode();

	String getCategoryName();

	LocalDateTime getMeetAt();

	/** null이면 정원 제한 없음 */
	Integer getCapacity();

	Integer getApprovedCount();

	String getStatus();

	LocalDateTime getCancelDeadlineAt();

}
