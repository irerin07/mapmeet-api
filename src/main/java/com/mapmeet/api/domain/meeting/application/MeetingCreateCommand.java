package com.mapmeet.api.domain.meeting.application;

import java.time.LocalDateTime;

import com.mapmeet.api.domain.meeting.domain.JoinType;
import com.mapmeet.api.domain.meeting.domain.ParticipationCondition;

/**
 * 모임 개설 입력. 시각은 방장이 입력한 간격(신청 마감 N시간 전, 체크인 N분 전·뒤) 그대로 받는다. 정원이 null이면 제한 없음.
 * createRequestKey는 소문자로 맞춘 멱등키(UUID)
 */
public record MeetingCreateCommand(long hostId, long placeId, long categoryId, String title, String description,
		LocalDateTime meetAt, Integer capacity, JoinType joinType, ParticipationCondition condition,
		int deadlineHoursBefore, int checkinStartMinutesBefore, int checkinEndMinutesAfter, String kakaoMapUrl,
		String createRequestKey) {
}
