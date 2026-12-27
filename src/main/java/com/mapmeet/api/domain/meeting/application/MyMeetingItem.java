package com.mapmeet.api.domain.meeting.application;

import java.time.LocalDateTime;

import com.mapmeet.api.domain.meeting.domain.MyMeetingRow;

/** 내 모임·지난 모임 목록 한 줄. 모임 부분은 전체 모임 목록과 같은 모양이다 */
public record MyMeetingItem(MyMeetingRow row, MeetingListItem meeting) {

	static MyMeetingItem of(MyMeetingRow row, LocalDateTime now) {
		return new MyMeetingItem(row, MeetingListItem.of(row.meeting(), now));
	}

}
