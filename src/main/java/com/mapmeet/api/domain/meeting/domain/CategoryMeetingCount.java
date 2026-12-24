package com.mapmeet.api.domain.meeting.domain;

/** 시군구 안에서 카테고리 하나의 모임 수 */
public record CategoryMeetingCount(String code, String name, long meetingCount) {
}
