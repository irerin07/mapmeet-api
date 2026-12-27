package com.mapmeet.api.domain.meeting.application;

import com.mapmeet.api.domain.meeting.domain.JoinType;
import com.mapmeet.api.domain.meeting.domain.MeetingSchedule;
import com.mapmeet.api.domain.meeting.domain.ParticipationCondition;

/** 모임 수정 입력. 바꾸지 않는 항목도 지금 값으로 온다. 정원이 null이면 제한 없음 */
public record MeetingEditCommand(long memberId, long meetingId, long placeId, long categoryId, String title,
		String description, MeetingSchedule schedule, Integer capacity, JoinType joinType,
		ParticipationCondition condition, String kakaoMapUrl) {

}
