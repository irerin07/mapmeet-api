package com.mapmeet.api.domain.meeting.domain;

import java.time.LocalDate;
import java.util.Set;

import lombok.Builder;

/**
 * 지도·목록에서 모임을 거르는 조건. 고르지 않은 조건은 거르지 않는다.
 *
 * @param applicableOnly 신청할 수 있는 모임만 (모집중이면서 신청 마감 전)
 * @param categoryIds 이 카테고리들의 모임만. 비어 있으면 전체
 * @param from 집합 날짜가 이날이거나 뒤인 모임만. null이면 제한 없음
 * @param to 집합 날짜가 이날이거나 앞인 모임만. null이면 제한 없음
 */
@Builder
public record MeetingFilter(boolean applicableOnly, Set<Long> categoryIds, LocalDate from, LocalDate to) {

	public MeetingFilter {
		categoryIds = (categoryIds != null) ? Set.copyOf(categoryIds) : Set.of();
	}

	/** 보기만 고르고 다른 조건은 고르지 않는다 */
	public static MeetingFilter viewing(boolean applicableOnly) {
		return MeetingFilter.builder().applicableOnly(applicableOnly).build();
	}

}
