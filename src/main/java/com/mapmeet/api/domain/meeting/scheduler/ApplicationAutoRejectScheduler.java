package com.mapmeet.api.domain.meeting.scheduler;

import com.mapmeet.api.domain.meeting.application.ApplicationAutoRejectService;
import lombok.RequiredArgsConstructor;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 신청 마감까지 승인받지 못한 신청을 자동으로 거절하는 주기 작업. 언제 도는지만 알고, 무엇을 거절할지는 서비스가 안다 */
@Component
@RequiredArgsConstructor
public class ApplicationAutoRejectScheduler {

	private final ApplicationAutoRejectService applicationAutoRejectService;

	/** 다음 실행(1분 뒤)을 막지 않으면서, 시계가 조금 늦은 서버가 이어서 또 돌지 않도록 잠금을 30초는 쥔다 */
	@Scheduled(cron = "0 * * * * *", zone = "Asia/Seoul")
	@SchedulerLock(name = "rejectOverdueApplications", lockAtMostFor = "10m", lockAtLeastFor = "30s")
	public void rejectOverdueApplications() {
		this.applicationAutoRejectService.rejectOverdue();
	}

}
