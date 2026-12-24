package com.mapmeet.api.domain.meeting.repository;

import java.time.LocalDateTime;

import com.mapmeet.api.domain.meeting.domain.MeetingStatus;
import com.mapmeet.api.domain.meeting.domain.QMeeting;
import com.querydsl.core.types.dsl.BooleanExpression;

/** 지도·목록 쿼리가 함께 쓰는 조건 */
final class MeetingConditions {

	private MeetingConditions() {
	}

	/**
	 * 지도·장소 목록에 보이는 모임. 취소·종료된 모임과 체크인 마감 시각이 된 모임은 항상 숨긴다. 신청 가능만 보기면 모집중이면서 신청 마감 전인
	 * 모임만 남긴다
	 */
	static BooleanExpression visible(QMeeting meeting, LocalDateTime now, boolean applicableOnly) {
		BooleanExpression shown = meeting.status.in(MeetingStatus.RECRUITING, MeetingStatus.FULL)
			.and(meeting.checkinEndAt.gt(now));
		if (!applicableOnly) {
			return shown;
		}

		return shown.and(meeting.status.eq(MeetingStatus.RECRUITING)).and(meeting.cancelDeadlineAt.gt(now));
	}

}
