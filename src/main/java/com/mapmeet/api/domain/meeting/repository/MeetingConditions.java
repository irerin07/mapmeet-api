package com.mapmeet.api.domain.meeting.repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Set;

import com.mapmeet.api.domain.meeting.domain.MeetingFilter;
import com.mapmeet.api.domain.meeting.domain.MeetingStatus;
import com.mapmeet.api.domain.meeting.domain.QMeeting;
import com.querydsl.core.types.dsl.BooleanExpression;

/** 지도·목록 쿼리가 함께 쓰는 조건 */
final class MeetingConditions {

	private MeetingConditions() {
	}

	/** 지도·목록에 보이는 모임 중 필터에 맞는 모임 */
	static BooleanExpression visible(QMeeting meeting, LocalDateTime now, MeetingFilter filter) {
		return visible(meeting, now, filter.applicableOnly()).and(inCategories(meeting, filter.categoryIds()))
			.and(meetsFrom(meeting, filter.from()))
			.and(meetsUntil(meeting, filter.to()));
	}

	private static BooleanExpression meetsFrom(QMeeting meeting, LocalDate from) {
		return (from != null) ? meeting.meetAt.goe(from.atStartOfDay()) : null;
	}

	/** 종료일도 포함하므로 다음 날 0시 전까지 */
	private static BooleanExpression meetsUntil(QMeeting meeting, LocalDate to) {
		return (to != null) ? meeting.meetAt.lt(to.plusDays(1).atStartOfDay()) : null;
	}

	/** 고른 카테고리가 없으면 null (Querydsl은 null 조건을 뺀다) */
	private static BooleanExpression inCategories(QMeeting meeting, Set<Long> categoryIds) {
		return categoryIds.isEmpty() ? null : meeting.category.id.in(categoryIds);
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
