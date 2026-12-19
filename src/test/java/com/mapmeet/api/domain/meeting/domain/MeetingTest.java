package com.mapmeet.api.domain.meeting.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

/**
 * 신청 마감은 모임 상태로 저장하지 않고, 신청 마감 시각(= 취소 기한)과 지금을 비교해 판단한다.
 */
class MeetingTest {

	private static final LocalDateTime MEET_AT = LocalDateTime.of(2027, 1, 10, 19, 0);

	private static final LocalDateTime DEADLINE = MEET_AT.minusHours(2);

	@Test
	void 신청_마감_시각_1분_전에는_신청_마감이_아니다() {
		Meeting meeting = meeting();

		assertThat(meeting.isApplicationClosed(DEADLINE.minusMinutes(1))).isFalse();
	}

	@Test
	void 신청_마감_시각이_되면_신청_마감이다() {
		Meeting meeting = meeting();

		assertThat(meeting.isApplicationClosed(DEADLINE)).isTrue();
	}

	private Meeting meeting() {
		return Meeting.builder()
			.title("저녁 모임")
			.description("같이 저녁 먹어요")
			.meetAt(MEET_AT)
			.capacity(4)
			.cancelDeadlineAt(DEADLINE)
			.checkinStartAt(MEET_AT.minusMinutes(20))
			.checkinEndAt(MEET_AT.plusMinutes(40))
			.build();
	}

}
