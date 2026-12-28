package com.mapmeet.api.domain.meeting.application;

import java.time.Clock;
import java.time.LocalDateTime;

import com.mapmeet.api.domain.meeting.domain.OverdueApplication;
import com.mapmeet.api.domain.meeting.repository.ParticipationRepository;
import com.mapmeet.api.global.error.LockFailure;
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

		// 하나가 실패해도 나머지는 거절한다
		for (OverdueApplication application : this.participationRepository.findOverdueApplications(now)) {
			try {
				this.overdueApplicationRejectService.reject(application, now);
			}
			catch (RuntimeException ex) {
				logFailure(application, ex);
			}
		}
	}

	/**
	 * 한 모임의 신청만 거절한다. 신청마다 회원 행부터 잠그므로, 모임을 잠근 트랜잭션 안에서 부르지 않는다. 사용자가 응답을 기다리는 중이라, 다른
	 * 요청이 회원이나 모임을 잡고 있으면 나머지는 다음 실행에 맡기고 그만둔다 (실패마다 잠금을 3초씩 기다린다). 예상하지 못한 오류는 그대로 내보낸다
	 */
	public void rejectOverdueOf(long meetingId, LocalDateTime now) {
		for (OverdueApplication application : this.participationRepository.findOverdueApplicationsOf(meetingId, now)) {
			try {
				this.overdueApplicationRejectService.reject(application, now);
			}
			catch (RuntimeException ex) {
				if (!LockFailure.isCauseOf(ex)) {
					throw ex;
				}

				logFailure(application, ex);
				return;
			}
		}
	}

	/** 거절하지 못한 신청은 다음 실행에서 다시 찾는다. 다시 해도 풀리지 않을 실패는 살펴보도록 error로 남긴다 */
	private static void logFailure(OverdueApplication application, RuntimeException ex) {
		if (LockFailure.isCauseOf(ex)) {
			log.warn("신청 {}을(를) 자동 거절하지 못해 다음 실행으로 미룹니다", application.participationId(), ex);
		}
		else {
			log.error("신청 {}을(를) 자동 거절하지 못했습니다. 다시 해도 풀리지 않을 수 있습니다", application.participationId(), ex);
		}
	}

}
