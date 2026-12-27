package com.mapmeet.api.domain.meeting.api;

import java.time.LocalDate;
import java.util.List;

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

	MeetingFilter toFilter() {
		return new MeetingFilter(this.applicableOnly == null || this.applicableOnly,
				FilterParameters.chosen(this.categoryId), this.from, this.to);
	}

	@AssertTrue(message = FilterParameters.PERIOD_MESSAGE)
	boolean isPeriod() {
		return FilterParameters.isPeriod(this.from, this.to);
	}

}
