package com.mapmeet.api.domain.meeting.application;

import java.time.Clock;
import java.time.LocalDateTime;

import com.mapmeet.api.domain.meeting.domain.OverdueApplication;
import com.mapmeet.api.domain.meeting.repository.ParticipationRepository;
import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;

/** 신청 마감까지 승인받지 못한 신청을 모두 자동으로 거절한다. 여러 번 돌거나 두 서버에서 함께 돌아도 결과가 같다 */
@Service
@RequiredArgsConstructor
public class ApplicationAutoRejectService {

	private final Clock clock;

	private final OverdueApplicationRejectService overdueApplicationRejectService;

	private final ParticipationRepository participationRepository;

	public void rejectOverdue() {
		LocalDateTime now = LocalDateTime.now(this.clock);

		for (OverdueApplication application : this.participationRepository.findOverdueApplications(now)) {
			this.overdueApplicationRejectService.reject(application, now);
		}
	}

}
