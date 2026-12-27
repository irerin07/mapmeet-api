package com.mapmeet.api.domain.meeting.application;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

import com.mapmeet.api.domain.meeting.domain.OverdueApplication;
import com.mapmeet.api.domain.meeting.repository.ParticipationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.stereotype.Service;

/** 신청 마감까지 승인받지 못한 신청을 모두 자동으로 거절한다. 여러 번 돌거나 두 서버에서 함께 돌아도 결과가 같다 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ApplicationAutoRejectService {

	private final Clock clock;

	private final OverdueApplicationRejectService overdueApplicationRejectService;

	private final ParticipationRepository participationRepository;

	public void rejectOverdue() {
		LocalDateTime now = LocalDateTime.now(this.clock);

		rejectAll(this.participationRepository.findOverdueApplications(now), now);
	}

	/** 한 모임의 신청만 거절한다. 신청마다 회원 행부터 잠그므로, 모임을 잠근 트랜잭션 안에서 부르지 않는다 */
	public void rejectOverdueOf(long meetingId, LocalDateTime now) {
		rejectAll(this.participationRepository.findOverdueApplicationsOf(meetingId, now), now);
	}

	private void rejectAll(List<OverdueApplication> applications, LocalDateTime now) {
		for (OverdueApplication application : applications) {
			rejectOrLeaveForNextRun(application, now);
		}
	}

	/** 하나가 실패해도(다른 요청이 회원이나 모임을 잡고 있음) 나머지는 거절한다. 남은 신청은 다음 실행에서 다시 찾는다 */
	private void rejectOrLeaveForNextRun(OverdueApplication application, LocalDateTime now) {
		try {
			this.overdueApplicationRejectService.reject(application, now);
		}
		catch (RuntimeException ex) {
			log.warn("신청 {}을(를) 자동 거절하지 못해 다음 실행으로 미룹니다", application.participationId(), ex);
		}
	}

}
