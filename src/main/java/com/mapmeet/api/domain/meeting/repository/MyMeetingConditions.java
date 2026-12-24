package com.mapmeet.api.domain.meeting.repository;

import java.time.LocalDateTime;

import com.mapmeet.api.domain.meeting.domain.MeetingStatus;
import com.mapmeet.api.domain.meeting.domain.MyMeetingPhase;
import com.mapmeet.api.domain.meeting.domain.QMeeting;
import com.querydsl.core.types.dsl.CaseBuilder;
import com.querydsl.core.types.dsl.NumberExpression;

/** 내 모임·지난 모임 쿼리가 함께 쓰는 조건. 단계({@link MyMeetingPhase})를 정하는 규칙은 여기 한 곳에만 있다 */
final class MyMeetingConditions {

	/** 방장이 종료하지 않은 모임은 집합 시각에서 이만큼 지나면 끝난 것으로 본다 (자동 종료와 같은 시간) */
	private static final int AUTO_END_HOURS = 48;

	private MyMeetingConditions() {
	}

	/** 지금 모임의 단계를 정렬할 수 있게 순번으로 */
	static NumberExpression<Integer> phaseOrder(QMeeting meeting, LocalDateTime now) {
		return new CaseBuilder().when(meeting.status.eq(MeetingStatus.CANCELED))
			.then(MyMeetingPhase.CANCELED.ordinal())
			.when(meeting.status.eq(MeetingStatus.ENDED).or(meeting.meetAt.loe(now.minusHours(AUTO_END_HOURS))))
			.then(MyMeetingPhase.COMPLETED.ordinal())
			.when(meeting.meetAt.loe(now))
			.then(MyMeetingPhase.ONGOING.ordinal())
			.otherwise(MyMeetingPhase.UPCOMING.ordinal());
	}

}
