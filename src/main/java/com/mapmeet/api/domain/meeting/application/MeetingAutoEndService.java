package com.mapmeet.api.domain.meeting.application;

import java.time.Clock;
import java.time.LocalDateTime;

import com.mapmeet.api.domain.meeting.repository.MeetingRepository;
import com.mapmeet.api.global.error.LockFailure;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.stereotype.Service;

/** 방장이 종료하지 않은 모임을 모두 자동으로 종료한다. 여러 번 돌거나 두 서버에서 함께 돌아도 결과가 같다 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MeetingAutoEndService {

	private final Clock clock;

	private final MeetingEndService meetingEndService;

	private final MeetingRepository meetingRepository;

	public void endOverdue() {
		LocalDateTime now = LocalDateTime.now(this.clock);

		for (long meetingId : this.meetingRepository.findIdsToEndAutomatically(now)) {
			endOrLeaveForNextRun(meetingId, now);
		}
	}

	/** 하나가 실패해도 나머지는 종료한다. 남은 모임은 다음 실행에서 다시 찾는다 */
	private void endOrLeaveForNextRun(long meetingId, LocalDateTime now) {
		try {
			this.meetingEndService.endAutomatically(meetingId, now);
		}
		catch (RuntimeException ex) {
			if (LockFailure.isCauseOf(ex)) {
				log.warn("모임 {}을(를) 자동 종료하지 못해 다음 실행으로 미룹니다", meetingId, ex);
			}
			else {
				log.error("모임 {}을(를) 자동 종료하지 못했습니다. 다시 해도 풀리지 않을 수 있습니다", meetingId, ex);
			}
		}
	}

}
