package com.mapmeet.api.domain.meeting.scheduler;

import com.mapmeet.api.domain.meeting.application.MeetingAutoEndService;
import lombok.RequiredArgsConstructor;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 방장이 종료하지 않은 모임을 자동으로 종료하는 주기 작업. 언제 도는지만 알고, 무엇을 종료할지는 서비스가 안다 */
@Component
@RequiredArgsConstructor
public class MeetingAutoEndScheduler {

	private final MeetingAutoEndService meetingAutoEndService;

	/** 금방 끝나는 작업이라, 시계가 조금 늦은 서버가 이어서 또 돌지 않도록 잠금을 1분은 쥔다 */
	@Scheduled(cron = "0 */10 * * * *", zone = "Asia/Seoul")
	@SchedulerLock(name = "endOverdueMeetings", lockAtMostFor = "10m", lockAtLeastFor = "1m")
	public void endOverdueMeetings() {
		this.meetingAutoEndService.endOverdue();
	}

}
