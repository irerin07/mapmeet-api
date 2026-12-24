package com.mapmeet.api.domain.meeting.api;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

import com.mapmeet.api.domain.meeting.domain.MyMeetingFilter;
import com.mapmeet.api.domain.meeting.domain.MyMeetingPhase;
import com.mapmeet.api.domain.meeting.domain.ParticipationRole;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** 내 모임 필터 요청의 입력 규칙과 기본값. 기간의 경계값은 같은 검사를 쓰는 MeetingFilterRequestTest가 맡는다 */
class MyMeetingFilterRequestTest {

	private static final LocalDate JAN_8 = LocalDate.of(2027, 1, 8);

	@Test
	void 아무것도_보내지_않으면_거르지_않는다() {
		assertThat(new MyMeetingFilterRequest(null, null, null, null, null).toFilter())
			.isEqualTo(MyMeetingFilter.builder().build());
	}

	@Test
	void 보낸_값이_필터에_담기고_빈_값은_무시한다() {
		MyMeetingFilterRequest request = new MyMeetingFilterRequest(
				Arrays.asList(MyMeetingPhase.ONGOING, null, MyMeetingPhase.CANCELED, MyMeetingPhase.ONGOING),
				ParticipationRole.HOST, Arrays.asList(1L, null, 2L, 1L), JAN_8, JAN_8.plusDays(2));

		assertThat(request.toFilter())
			.isEqualTo(new MyMeetingFilter(Set.of(MyMeetingPhase.ONGOING, MyMeetingPhase.CANCELED),
					ParticipationRole.HOST, Set.of(1L, 2L), JAN_8, JAN_8.plusDays(2)));
	}

	@Test
	void 종료일이_시작일보다_빠르면_거부한다() {
		MyMeetingFilterRequest request = new MyMeetingFilterRequest(List.of(), null, List.of(), JAN_8,
				JAN_8.minusDays(1));

		try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
			assertThat(factory.getValidator().validate(request))
				.extracting((violation) -> violation.getPropertyPath().toString())
				.containsExactly("period");
		}
	}

}
