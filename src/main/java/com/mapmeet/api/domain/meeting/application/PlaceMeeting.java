package com.mapmeet.api.domain.meeting.application;

import java.time.LocalDateTime;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.PlaceMeetingRow;

/** 장소의 모임 목록 한 줄과, 지금 기준으로 신청 마감인지 */
public record PlaceMeeting(PlaceMeetingRow row, boolean applicationClosed) {

	static PlaceMeeting of(PlaceMeetingRow row, LocalDateTime now) {
		return new PlaceMeeting(row, Meeting.isApplicationClosed(row.getCancelDeadlineAt(), now));
	}

}
