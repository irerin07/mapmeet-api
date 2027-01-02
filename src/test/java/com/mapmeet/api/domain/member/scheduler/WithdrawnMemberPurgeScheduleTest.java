package com.mapmeet.api.domain.member.scheduler;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.ZoneId;
import java.time.ZonedDateTime;

import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.junit.jupiter.api.Test;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.support.CronExpression;

/** 언제 도는지만 본다. 스케줄을 끄고 켜는 것은 ExpiredRefreshTokenCleanupScheduleTest가 맡는다 */
class WithdrawnMemberPurgeScheduleTest {

	@Test
	void 파기는_매일_한국_시간_새벽_4시_10분에_서버_한_대에서만_돈다() throws Exception {
		Scheduled schedule = WithdrawnMemberPurgeScheduler.class.getMethod("purgeWithdrawnMembers")
			.getAnnotation(Scheduled.class);
		assertThat(schedule).isNotNull();

		ZonedDateTime next = CronExpression.parse(schedule.cron())
			.next(ZonedDateTime.of(2027, 1, 4, 4, 10, 0, 0, ZoneId.of(schedule.zone())));

		assertThat(next).isEqualTo(ZonedDateTime.of(2027, 1, 5, 4, 10, 0, 0, ZoneId.of("Asia/Seoul")));
		assertThat(WithdrawnMemberPurgeScheduler.class.getMethod("purgeWithdrawnMembers")
			.isAnnotationPresent(SchedulerLock.class)).isTrue();
	}

}
