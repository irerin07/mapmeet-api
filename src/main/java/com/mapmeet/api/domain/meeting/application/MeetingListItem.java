package com.mapmeet.api.domain.meeting.application;

import java.time.LocalDateTime;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.MeetingListRow;

/** 전체 모임 목록 한 줄과, 지금 기준으로 신청 마감인지 */
public record MeetingListItem(MeetingListRow row, boolean applicationClosed) {

	static MeetingListItem of(MeetingListRow row, LocalDateTime now) {
		return new MeetingListItem(row, Meeting.isApplicationClosed(row.getMeeting().getCancelDeadlineAt(), now));
	}

}
