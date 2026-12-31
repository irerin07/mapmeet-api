package com.mapmeet.api.domain.meeting.api;

import java.time.LocalDate;

/** 요청으로 받는 날짜의 범위. 시각 계산이나 DB가 다룰 수 없는 먼 날짜가 안쪽까지 가지 않게 막는다 */
final class SupportedDates {

	private static final LocalDate EARLIEST = LocalDate.of(2000, 1, 1);

	private static final LocalDate LATEST = LocalDate.of(2099, 12, 31);

	private SupportedDates() {
	}

	static boolean contains(LocalDate date) {
		return !date.isBefore(EARLIEST) && !date.isAfter(LATEST);
	}

}
