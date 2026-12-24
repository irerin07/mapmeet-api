package com.mapmeet.api.domain.meeting.api;

import java.time.LocalDate;
import java.util.List;

import com.mapmeet.api.domain.meeting.domain.MyMeetingFilter;
import com.mapmeet.api.domain.meeting.domain.MyMeetingPhase;
import com.mapmeet.api.domain.meeting.domain.ParticipationRole;
import jakarta.validation.constraints.AssertTrue;

import org.springframework.format.annotation.DateTimeFormat;

/** 내 모임·지난 모임의 필터. 보내지 않은 조건은 거르지 않는다. 여러 번 보내는 단계·카테고리도 쿼리 파라미터 이름대로 단수형이다 */
public record MyMeetingFilterRequest(List<MyMeetingPhase> phase, ParticipationRole role, List<Long> categoryId,
		@DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
		@DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {

	MyMeetingFilter toFilter() {
		return new MyMeetingFilter(FilterParameters.chosen(this.phase), this.role,
				FilterParameters.chosen(this.categoryId), this.from, this.to);
	}

	@AssertTrue(message = FilterParameters.PERIOD_MESSAGE)
	boolean isPeriod() {
		return FilterParameters.isPeriod(this.from, this.to);
	}

}
