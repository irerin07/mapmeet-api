package com.mapmeet.api.domain.meeting.api;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import com.mapmeet.api.domain.meeting.domain.MeetingFilter;
import jakarta.validation.constraints.AssertTrue;

import org.springframework.format.annotation.DateTimeFormat;

/**
 * 지도·목록의 보기와 필터. 보내지 않은 조건은 거르지 않고, 보기(applicableOnly)만 기본이 true다. 쿼리 파라미터 이름을 그대로 쓰므로 여러
 * 번 보내는 카테고리도 단수형이다
 */
public record MeetingFilterRequest(Boolean applicableOnly, List<Long> categoryId,
		@DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
		@DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {

	/** DB가 다룰 수 없는 먼 날짜가 쿼리까지 가지 않게 막는 범위 */
	private static final LocalDate EARLIEST = LocalDate.of(2000, 1, 1);

	private static final LocalDate LATEST = LocalDate.of(2099, 12, 31);

	MeetingFilter toFilter() {
		return new MeetingFilter(this.applicableOnly == null || this.applicableOnly, categoryIds(), this.from, this.to);
	}

	/** {@code categoryId=}처럼 값 없이 보낸 것은 고르지 않은 것으로 본다 */
	private Set<Long> categoryIds() {
		if (this.categoryId == null) {
			return Set.of();
		}

		return this.categoryId.stream().filter(Objects::nonNull).collect(Collectors.toSet());
	}

	@AssertTrue(message = "날짜를 확인해 주세요. 종료일은 시작일과 같거나 뒤여야 합니다.")
	boolean isPeriod() {
		if (!isSupported(this.from) || !isSupported(this.to)) {
			return false;
		}

		return this.from == null || this.to == null || !this.to.isBefore(this.from);
	}

	private static boolean isSupported(LocalDate date) {
		return date == null || (!date.isBefore(EARLIEST) && !date.isAfter(LATEST));
	}

}
