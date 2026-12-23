package com.mapmeet.api.domain.member.scheduler;

import com.mapmeet.api.domain.member.application.ExpiredRefreshTokenCleanupService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 만료된 리프레시 토큰을 정리하는 주기 작업. 언제 도는지만 알고, 무엇을 지울지는 서비스가 안다 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ExpiredRefreshTokenCleanupScheduler {

	private final ExpiredRefreshTokenCleanupService expiredRefreshTokenCleanupService;

	/** 금방 끝나는 작업이라, 시계가 조금 늦은 서버가 이어서 또 돌지 않도록 잠금을 1분은 쥔다 */
	@Scheduled(cron = "0 0 4 * * *", zone = "Asia/Seoul")
	@SchedulerLock(name = "deleteExpiredRefreshTokens", lockAtMostFor = "10m", lockAtLeastFor = "1m")
	public void deleteExpiredRefreshTokens() {
		int deleted = this.expiredRefreshTokenCleanupService.deleteExpired();

		log.info("만료된 리프레시 토큰 {}개를 지웠습니다", deleted);
	}

}
