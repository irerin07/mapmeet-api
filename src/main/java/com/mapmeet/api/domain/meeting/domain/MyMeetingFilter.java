package com.mapmeet.api.domain.meeting.domain;

import java.time.LocalDate;
import java.util.Set;

import lombok.Builder;

/**
 * 내 모임·지난 모임을 거르는 조건. 고르지 않은 조건은 거르지 않는다.
 *
 * @param phases 이 단계들의 모임만. 비어 있으면 전체
 * @param role 내가 방장인 모임만, 또는 참가자인 모임만. null이면 둘 다
 * @param categoryIds 이 카테고리들의 모임만. 비어 있으면 전체
 * @param from 집합 날짜가 이날이거나 뒤인 모임만. null이면 제한 없음
 * @param to 집합 날짜가 이날이거나 앞인 모임만. null이면 제한 없음
 */
@Builder
public record MyMeetingFilter(Set<MyMeetingPhase> phases, ParticipationRole role, Set<Long> categoryIds, LocalDate from,
		LocalDate to) {

	public MyMeetingFilter {
		phases = (phases != null) ? Set.copyOf(phases) : Set.of();
		categoryIds = (categoryIds != null) ? Set.copyOf(categoryIds) : Set.of();
	}

}
