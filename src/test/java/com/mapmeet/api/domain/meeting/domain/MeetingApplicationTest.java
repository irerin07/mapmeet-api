package com.mapmeet.api.domain.meeting.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import org.springframework.test.util.ReflectionTestUtils;

/** 모임이 참가 신청과 승인을 받을 수 있는지. 신청 마감 시각의 경계값은 MeetingTest가 맡는다 */
class MeetingApplicationTest {

	private static final LocalDateTime MEET_AT = LocalDateTime.of(2027, 1, 10, 19, 0);

	@ParameterizedTest
	@CsvSource({ "RECRUITING, true", "FULL, true", "ENDED, false", "CANCELED, false" })
	void 모집중이거나_마감된_모임만_진행_중이다(MeetingStatus status, boolean active) {
		Meeting meeting = meeting();
		ReflectionTestUtils.setField(meeting, "status", status);

		assertThat(meeting.isActive()).isEqualTo(active);
	}

	private static Meeting meeting() {
		return Meeting.builder()
			.title("저녁 모임")
			.description("같이 저녁 먹어요")
			.meetAt(MEET_AT)
			.capacity(4)
			.cancelDeadlineAt(MEET_AT.minusHours(2))
			.checkinStartAt(MEET_AT.minusMinutes(20))
			.checkinEndAt(MEET_AT.plusMinutes(40))
			.build();
	}

}
