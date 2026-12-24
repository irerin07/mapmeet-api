package com.mapmeet.api.domain.meeting.repository;

import java.time.LocalDateTime;
import java.util.Set;

import com.mapmeet.api.domain.meeting.domain.MeetingStatus;
import com.mapmeet.api.domain.meeting.domain.MyMeetingFilter;
import com.mapmeet.api.domain.meeting.domain.MyMeetingPhase;
import com.mapmeet.api.domain.meeting.domain.ParticipationRole;
import com.mapmeet.api.domain.meeting.domain.QMeeting;
import com.mapmeet.api.domain.meeting.domain.QParticipation;
import com.querydsl.core.types.OrderSpecifier;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.core.types.dsl.Expressions;
import com.querydsl.core.types.dsl.CaseBuilder;
import com.querydsl.core.types.dsl.DateTimeExpression;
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

	/** 끝난 모임: 완료됐거나 취소됨 */
	static BooleanExpression over(QMeeting meeting, LocalDateTime now) {
		return inPhases(meeting, now, Set.of(MyMeetingPhase.COMPLETED, MyMeetingPhase.CANCELED));
	}

	/** 필터에 맞는 모임 (카테고리·날짜는 지도·전체 목록과 같은 조건) */
	static BooleanExpression matches(QParticipation participation, QMeeting meeting, LocalDateTime now,
			MyMeetingFilter filter) {
		return Expressions.allOf(inPhases(meeting, now, filter.phases()), hasRole(participation, filter.role()),
				MeetingConditions.inCategories(meeting, filter.categoryIds()),
				MeetingConditions.meetsFrom(meeting, filter.from()),
				MeetingConditions.meetsUntil(meeting, filter.to()));
	}

	private static BooleanExpression inPhases(QMeeting meeting, LocalDateTime now, Set<MyMeetingPhase> phases) {
		return phases.isEmpty() ? null
				: phaseOrder(meeting, now).in(phases.stream().map(MyMeetingPhase::ordinal).toList());
	}

	private static BooleanExpression hasRole(QParticipation participation, ParticipationRole role) {
		return (role != null) ? participation.role.eq(role) : null;
	}

	/** 단계 순이고, 진행중·모집중은 집합 시각이 가까운 순, 완료·취소는 최근 순, 집합 시각이 같으면 먼저 만든 순 */
	static OrderSpecifier<?>[] phaseThenDate(QMeeting meeting, LocalDateTime now) {
		NumberExpression<Integer> phaseOrder = phaseOrder(meeting, now);
		// 완료·취소는 모두 같은 값을 주어, 다음 기준인 최근 순으로 정렬되게 한다
		DateTimeExpression<LocalDateTime> meetAtUnlessOver = new CaseBuilder()
			.when(phaseOrder.lt(MyMeetingPhase.COMPLETED.ordinal()))
			.then(meeting.meetAt)
			.otherwise(now);

		return new OrderSpecifier<?>[] { phaseOrder.asc(), meetAtUnlessOver.asc(), meeting.meetAt.desc(),
				meeting.id.asc() };
	}

}
