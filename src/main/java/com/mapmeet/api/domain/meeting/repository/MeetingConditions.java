package com.mapmeet.api.domain.meeting.repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Set;

import com.mapmeet.api.domain.meeting.domain.MeetingFilter;
import com.mapmeet.api.domain.meeting.domain.MeetingStatus;
import com.mapmeet.api.domain.meeting.domain.QMeeting;
import com.querydsl.core.types.dsl.BooleanExpression;

/** 지도·목록 쿼리가 함께 쓰는 조건. null을 돌려주는 조건은 거르지 않는다는 뜻이다 (Querydsl이 뺀다) */
final class MeetingConditions {

	private MeetingConditions() {
	}

	/** 지도·목록에 보이는 모임 중 필터에 맞는 모임. 취소·종료된 모임과 체크인 마감 시각이 된 모임은 필터와 상관없이 항상 숨긴다 */
	static BooleanExpression visible(QMeeting meeting, LocalDateTime now, MeetingFilter filter) {
		return meeting.status.in(MeetingStatus.RECRUITING, MeetingStatus.FULL)
			.and(meeting.checkinEndAt.gt(now))
			.and(filter.applicableOnly() ? applicable(meeting, now) : null)
			.and(inCategories(meeting, filter.categoryIds()))
			.and(meetsFrom(meeting, filter.from()))
			.and(meetsUntil(meeting, filter.to()));
	}

	/** 신청할 수 있는 모임: 모집중이면서 신청 마감 전 */
	private static BooleanExpression applicable(QMeeting meeting, LocalDateTime now) {
		return meeting.status.eq(MeetingStatus.RECRUITING).and(meeting.cancelDeadlineAt.gt(now));
	}

	private static BooleanExpression inCategories(QMeeting meeting, Set<Long> categoryIds) {
		return categoryIds.isEmpty() ? null : meeting.category.id.in(categoryIds);
	}

	private static BooleanExpression meetsFrom(QMeeting meeting, LocalDate from) {
		return (from != null) ? meeting.meetAt.goe(from.atStartOfDay()) : null;
	}

	/** 종료일도 포함하므로 다음 날 0시 전까지 */
	private static BooleanExpression meetsUntil(QMeeting meeting, LocalDate to) {
		return (to != null) ? meeting.meetAt.lt(to.plusDays(1).atStartOfDay()) : null;
	}

}
