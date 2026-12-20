package com.mapmeet.api.domain.meeting.domain;

import java.time.LocalDateTime;

/** 모임의 시각들. 방장이 입력한 시간 간격을 집합 시각에서 계산한다 */
public record MeetingSchedule(LocalDateTime meetAt, LocalDateTime cancelDeadlineAt, LocalDateTime checkinStartAt,
		LocalDateTime checkinEndAt) {

	public static MeetingSchedule of(LocalDateTime meetAt, int deadlineHoursBefore, int checkinStartMinutesBefore,
			int checkinEndMinutesAfter) {
		return new MeetingSchedule(meetAt, meetAt.minusHours(deadlineHoursBefore),
				meetAt.minusMinutes(checkinStartMinutesBefore), meetAt.plusMinutes(checkinEndMinutesAfter));
	}

}
