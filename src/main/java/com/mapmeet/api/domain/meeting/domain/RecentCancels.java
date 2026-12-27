package com.mapmeet.api.domain.meeting.domain;

import java.time.LocalDateTime;
import java.util.Optional;

/** 한 방장이 최근 24시간 안에 참가자 없는 모임을 취소한 횟수와 마지막 취소 시각. 모임 개설을 막을지 판단한다 */
public record RecentCancels(long count, LocalDateTime lastCanceledAt) {

	private static final int RESTRICTING_COUNT = 3;

	private static final int WINDOW_HOURS = 24;

	private static final int RESTRICTION_HOURS = 24;

	/** 이 시각보다 뒤에 취소한 모임만 센다 */
	public static LocalDateTime windowStart(LocalDateTime now) {
		return now.minusHours(WINDOW_HOURS);
	}

	/** 개설을 막을 종료 시각. 막지 않으면 비어 있다 */
	public Optional<LocalDateTime> createRestrictedUntil() {
		if (this.count < RESTRICTING_COUNT) {
			return Optional.empty();
		}

		return Optional.of(this.lastCanceledAt.plusHours(RESTRICTION_HOURS));
	}

}
