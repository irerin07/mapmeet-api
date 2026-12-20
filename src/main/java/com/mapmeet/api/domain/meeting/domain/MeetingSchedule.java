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

	/** 신청 마감 시각이 지금이거나 이미 지났으면 아무도 신청할 수 없으므로 개설할 수 없다 */
	public boolean isDeadlinePassedAt(LocalDateTime now) {
		return !this.cancelDeadlineAt.isAfter(now);
	}

}
