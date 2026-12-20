package com.mapmeet.api.domain.meeting.domain;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** 모임의 시각들. 방장이 입력한 시간 간격을 집합 시각에서 계산한다 */
public record MeetingSchedule(LocalDateTime meetAt, LocalDateTime cancelDeadlineAt, LocalDateTime checkinStartAt,
		LocalDateTime checkinEndAt) {

	public static MeetingSchedule of(LocalDateTime meetAt, int deadlineHoursBefore, int checkinStartMinutesBefore,
			int checkinEndMinutesAfter) {
		return new MeetingSchedule(meetAt, meetAt.minusHours(deadlineHoursBefore),
				meetAt.minusMinutes(checkinStartMinutesBefore), meetAt.plusMinutes(checkinEndMinutesAfter));
	}

	/** 신청 마감 시각이 지금이거나 이미 지났으면 아무도 신청할 수 없으므로 개설할 수 없다 */
	public boolean isDeadlinePassedAt(LocalDateTime now) {
		return !this.cancelDeadlineAt.isAfter(now);
	}

	/**
	 * 집합 날짜가 오늘 + 2개월 날짜보다 뒤면 너무 먼 모임이다. 날짜로만 비교하고, 달 끝은 그 달 마지막 날로 맞춘다 (12/31 + 2개월 =
	 * 2/28)
	 */
	public boolean isTooFarFrom(LocalDate today) {
		return this.meetAt.toLocalDate().isAfter(today.plusMonths(2));
	}

}
