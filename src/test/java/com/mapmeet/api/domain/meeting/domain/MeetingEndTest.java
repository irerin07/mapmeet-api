package com.mapmeet.api.domain.meeting.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** 모임 종료. 방장은 체크인 마감 시각부터 종료할 수 있다 (2026-12-27 결정) */
class MeetingEndTest {

	private static final LocalDateTime MEET_AT = LocalDateTime.of(2027, 1, 10, 19, 0);

	/** 체크인 마감은 19:40. 더 일찍 종료하면 늦게 온 참가자가 체크인하지 못한다 */
	@ParameterizedTest
	@CsvSource({ "2027-01-10T19:00:00, false", "2027-01-10T19:39:59, false", "2027-01-10T19:40:00, true",
			"2027-01-11T19:00:00, true" })
	void 방장은_체크인_마감_시각부터_종료할_수_있다(LocalDateTime now, boolean endable) {
		assertThat(meeting().isEndableAt(now)).isEqualTo(endable);
	}

	@Test
	void 종료하면_종료_상태가_되고_종료_시각이_남는다() {
		Meeting meeting = meeting();
		LocalDateTime now = MEET_AT.plusHours(1);

		meeting.end(now);

		assertThat(meeting.getStatus()).isEqualTo(MeetingStatus.ENDED);
		assertThat(meeting.getEndedAt()).isEqualTo(now);
		assertThat(meeting.isActive()).isFalse();
	}

	private static Meeting meeting() {
		return Meeting.builder()
			.meetAt(MEET_AT)
			.capacity(4)
			.cancelDeadlineAt(MEET_AT.minusHours(2))
			.checkinStartAt(MEET_AT.minusMinutes(20))
			.checkinEndAt(MEET_AT.plusMinutes(40))
			.build();
	}

}
