package com.mapmeet.api.domain.meeting.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * 방장은 집합 시각과 함께 신청 마감(집합 N시간 전), 체크인 시작(집합 N분 전)·끝(집합 N분 뒤)을 정한다. 실제 시각은 집합 시각에서 계산한다.
 */
class MeetingScheduleTest {

	private static final LocalDateTime MEET_AT = LocalDateTime.of(2027, 1, 10, 19, 0);

	@Test
	void 집합_시각과_입력한_시간으로_신청_마감과_체크인_시각을_계산한다() {
		MeetingSchedule schedule = MeetingSchedule.of(MEET_AT, 3, 20, 40);

		assertThat(schedule.meetAt()).isEqualTo(MEET_AT);
		assertThat(schedule.cancelDeadlineAt()).isEqualTo(LocalDateTime.of(2027, 1, 10, 16, 0));
		assertThat(schedule.checkinStartAt()).isEqualTo(LocalDateTime.of(2027, 1, 10, 18, 40));
		assertThat(schedule.checkinEndAt()).isEqualTo(LocalDateTime.of(2027, 1, 10, 19, 40));
	}

	@Test
	void 신청_마감_시각이_1분_뒤면_아직_개설할_수_있다() {
		MeetingSchedule schedule = MeetingSchedule.of(MEET_AT, 3, 20, 40);

		assertThat(schedule.isDeadlinePassedAt(schedule.cancelDeadlineAt().minusMinutes(1))).isFalse();
	}

	@Test
	void 신청_마감_시각이_지금이면_개설할_수_없다() {
		MeetingSchedule schedule = MeetingSchedule.of(MEET_AT, 3, 20, 40);

		assertThat(schedule.isDeadlinePassedAt(schedule.cancelDeadlineAt())).isTrue();
	}

	@ParameterizedTest(name = "{0}에 {1} 모임 → 너무 멀다: {2}")
	@CsvSource({ "2026-10-25, 2026-12-25, false", "2026-10-24, 2026-12-25, true", "2026-12-31, 2027-02-28, false",
			"2026-12-31, 2027-03-01, true" })
	void 집합_날짜는_오늘에서_2개월_뒤_날짜까지_열_수_있다(LocalDate today, LocalDate meetDate, boolean tooFar) {
		MeetingSchedule schedule = MeetingSchedule.of(meetDate.atTime(19, 0), 3, 20, 40);

		assertThat(schedule.isTooFarFrom(today)).isEqualTo(tooFar);
	}

	@Test
	void 체크인을_집합_0분_전부터_시작하면_집합_시각에_시작한다() {
		MeetingSchedule schedule = MeetingSchedule.of(MEET_AT, 1, 0, 10);

		assertThat(schedule.checkinStartAt()).isEqualTo(MEET_AT);
		assertThat(schedule.checkinEndAt()).isEqualTo(MEET_AT.plusMinutes(10));
	}

}
