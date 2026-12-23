package com.mapmeet.api.domain.member.scheduler;

import com.mapmeet.api.domain.member.application.ExpiredRefreshTokenCleanupService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.stereotype.Component;

/** 만료된 리프레시 토큰을 정리하는 주기 작업. 언제 도는지만 알고, 무엇을 지울지는 서비스가 안다 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ExpiredRefreshTokenCleanupScheduler {

	private final ExpiredRefreshTokenCleanupService expiredRefreshTokenCleanupService;

	public void deleteExpiredRefreshTokens() {
		int deleted = this.expiredRefreshTokenCleanupService.deleteExpired();

		log.info("만료된 리프레시 토큰 {}개를 지웠습니다", deleted);
	}

}
