package com.mapmeet.api.domain.meeting.application;

import java.time.LocalDateTime;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.repository.MeetingRepository;
import com.mapmeet.api.global.error.ApiException;
import com.mapmeet.api.global.error.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.hibernate.exception.ConstraintViolationException;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

/**
 * 방장이 같은 집합 시각에 진행 중 모임을 둘 갖지 못하게 한다. 규칙은 DB 제약(uk_meeting_active_meet_at)이 지킨다. 미리 확인하는
 * 것은 다른 검사와 오류 순서를 맞추려는 것이고, 동시에 열거나 고치면 둘 다 통과할 수 있어 저장할 때 제약 위반도 같은 오류로 바꾼다
 */
@Component
@RequiredArgsConstructor
class HostScheduleGuard {

	private final MeetingRepository meetingRepository;

	/** 이 시각에 방장의 진행 중 모임이 이미 있으면 409 {@code HOST_SCHEDULE_CONFLICT} */
	void checkFree(long hostId, LocalDateTime meetAt) {
		if (this.meetingRepository.existsActiveHostedMeetingAt(hostId, meetAt)) {
			throw new ApiException(ErrorCode.HOST_SCHEDULE_CONFLICT);
		}
	}

	/** 새 모임이나 고친 모임을 바로 DB에 보낸다. 그사이 겹치는 모임이 생겼으면 409 {@code HOST_SCHEDULE_CONFLICT} */
	void save(Meeting meeting) {
		try {
			this.meetingRepository.saveAndFlush(meeting);
		}
		catch (DataIntegrityViolationException ex) {
			throw isScheduleConflict(ex) ? new ApiException(ErrorCode.HOST_SCHEDULE_CONFLICT) : ex;
		}
	}

	private static boolean isScheduleConflict(DataIntegrityViolationException ex) {
		return ex.getCause() instanceof ConstraintViolationException violation
				&& String.valueOf(violation.getConstraintName()).endsWith("uk_meeting_active_meet_at");
	}

}
