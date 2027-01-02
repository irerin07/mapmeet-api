package com.mapmeet.api.domain.member.scheduler;

import com.mapmeet.api.domain.member.application.WithdrawnMemberPurgeService;
import lombok.RequiredArgsConstructor;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 탈퇴하고 1년이 지난 회원의 개인정보와 기록을 파기하는 주기 작업. 언제 도는지만 알고, 누구를 파기할지는 서비스가 안다 */
@Component
@RequiredArgsConstructor
public class WithdrawnMemberPurgeScheduler {

	private final WithdrawnMemberPurgeService withdrawnMemberPurgeService;

	/** 만료 토큰 정리(04:00)와 겹치지 않게 조금 뒤에 돈다. 한 명씩 지워 오래 걸릴 수 있어 잠금을 1시간까지 쥔다 */
	@Scheduled(cron = "0 10 4 * * *", zone = "Asia/Seoul")
	@SchedulerLock(name = "purgeWithdrawnMembers", lockAtMostFor = "1h", lockAtLeastFor = "1m")
	public void purgeWithdrawnMembers() {
		this.withdrawnMemberPurgeService.purgeDue();
	}

}
