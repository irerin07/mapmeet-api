package com.mapmeet.api.domain.meeting.api;

import com.mapmeet.api.domain.meeting.domain.CategoryMeetingCount;

/** 시군구 안에서 카테고리 하나의 모임 수 */
public record CategoryMeetingCountResponse(String code, String name, long meetingCount) {

	static CategoryMeetingCountResponse from(CategoryMeetingCount count) {
		return new CategoryMeetingCountResponse(count.code(), count.name(), count.meetingCount());
	}

}
