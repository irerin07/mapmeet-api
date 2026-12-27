package com.mapmeet.api.domain.meeting.api;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/** 모임 목록 필터 요청들이 함께 쓰는 입력 규칙 */
final class FilterParameters {

	static final String PERIOD_MESSAGE = "날짜를 확인해 주세요. 종료일은 시작일과 같거나 뒤여야 합니다.";

	/** DB가 다룰 수 없는 먼 날짜가 쿼리까지 가지 않게 막는 범위 */
	private static final LocalDate EARLIEST = LocalDate.of(2000, 1, 1);

	private static final LocalDate LATEST = LocalDate.of(2099, 12, 31);

	private FilterParameters() {
	}

	/** {@code categoryId=}처럼 값 없이 보낸 것은 고르지 않은 것으로 본다 */
	static <T> Set<T> chosen(List<T> values) {
		if (values == null) {
			return Set.of();
		}

		return values.stream().filter(Objects::nonNull).collect(Collectors.toSet());
	}

	/** 한쪽만 보내도 된다. 둘 다 보내면 종료일이 시작일과 같거나 뒤여야 한다 */
	static boolean isPeriod(LocalDate from, LocalDate to) {
		if (!isSupported(from) || !isSupported(to)) {
			return false;
		}

		return from == null || to == null || !to.isBefore(from);
	}

	private static boolean isSupported(LocalDate date) {
		return date == null || (!date.isBefore(EARLIEST) && !date.isAfter(LATEST));
	}

}
