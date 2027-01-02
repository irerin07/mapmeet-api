package com.mapmeet.api.domain.member.scheduler;

import com.mapmeet.api.domain.member.application.EndedRejoinRestrictionCleanupService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 끝난 재가입 제한을 정리하는 주기 작업. 언제 도는지만 알고, 무엇을 지울지는 서비스가 안다 */
@Slf4j
@Component
@RequiredArgsConstructor
public class EndedRejoinRestrictionCleanupScheduler {

	private final EndedRejoinRestrictionCleanupService endedRejoinRestrictionCleanupService;

	/** 금방 끝나는 작업이라, 시계가 조금 늦은 서버가 이어서 또 돌지 않도록 잠금을 1분은 쥔다 */
	@Scheduled(cron = "0 20 4 * * *", zone = "Asia/Seoul")
	@SchedulerLock(name = "deleteEndedRejoinRestrictions", lockAtMostFor = "10m", lockAtLeastFor = "1m")
	public void deleteEndedRejoinRestrictions() {
		int deleted = this.endedRejoinRestrictionCleanupService.deleteEnded();

		log.info("끝난 재가입 제한 {}개를 지웠습니다", deleted);
	}

}
