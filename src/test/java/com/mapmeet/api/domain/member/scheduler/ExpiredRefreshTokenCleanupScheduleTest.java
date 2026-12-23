package com.mapmeet.api.domain.member.scheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import java.time.ZoneId;
import java.time.ZonedDateTime;

import com.mapmeet.api.domain.member.application.ExpiredRefreshTokenCleanupService;
import com.mapmeet.api.global.config.SchedulingConfig;
import org.junit.jupiter.api.Test;

import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.config.ScheduledTaskHolder;
import org.springframework.scheduling.support.CronExpression;

/** 언제 도는지와 끌 수 있는지만 본다. DB 없이 스케줄 설정만 띄운다 */
class ExpiredRefreshTokenCleanupScheduleTest {

	private final ApplicationContextRunner runner = new ApplicationContextRunner()
		.withUserConfiguration(SchedulingConfig.class)
		.withBean(ExpiredRefreshTokenCleanupScheduler.class,
				() -> new ExpiredRefreshTokenCleanupScheduler(mock(ExpiredRefreshTokenCleanupService.class)));

	@Test
	void 정리_작업은_매일_한국_시간_새벽_4시에_돈다() throws Exception {
		Scheduled schedule = ExpiredRefreshTokenCleanupScheduler.class.getMethod("deleteExpiredRefreshTokens")
			.getAnnotation(Scheduled.class);
		assertThat(schedule).isNotNull();

		ZonedDateTime next = CronExpression.parse(schedule.cron())
			.next(ZonedDateTime.of(2027, 1, 4, 4, 0, 0, 0, ZoneId.of(schedule.zone())));

		assertThat(next).isEqualTo(ZonedDateTime.of(2027, 1, 5, 4, 0, 0, 0, ZoneId.of("Asia/Seoul")));
	}

	@Test
	void 아무_설정이_없으면_정리_작업이_등록된다() {
		this.runner.run((context) -> assertThat(context.getBeansOfType(ScheduledTaskHolder.class).values())
			.flatExtracting(ScheduledTaskHolder::getScheduledTasks)
			.hasSize(1));
	}

	@Test
	void 스케줄을_끄면_정리_작업이_등록되지_않는다() {
		this.runner.withPropertyValues("mapmeet.scheduling.enabled=false")
			.run((context) -> assertThat(context.getBeansOfType(ScheduledTaskHolder.class).values())
				.flatExtracting(ScheduledTaskHolder::getScheduledTasks)
				.isEmpty());
	}

}
