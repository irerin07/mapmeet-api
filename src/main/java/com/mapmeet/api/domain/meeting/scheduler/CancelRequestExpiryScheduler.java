package com.mapmeet.api.domain.meeting.scheduler;

import com.mapmeet.api.domain.meeting.application.CancelRequestExpiryService;
import lombok.RequiredArgsConstructor;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 시간이 다 된 취소 요청을 끝내는 주기 작업. 언제 도는지만 알고, 어떻게 끝낼지는 서비스가 안다 */
@Component
@RequiredArgsConstructor
public class CancelRequestExpiryScheduler {

	private final CancelRequestExpiryService cancelRequestExpiryService;

	/** 다음 실행(1분 뒤)을 막지 않으면서, 시계가 조금 늦은 서버가 이어서 또 돌지 않도록 잠금을 30초는 쥔다 */
	@Scheduled(cron = "0 * * * * *", zone = "Asia/Seoul")
	@SchedulerLock(name = "closeExpiredCancelRequests", lockAtMostFor = "10m", lockAtLeastFor = "30s")
	public void closeExpiredCancelRequests() {
		this.cancelRequestExpiryService.closeExpired();
	}

}
