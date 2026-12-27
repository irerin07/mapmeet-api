package com.mapmeet.api.domain.meeting.scheduler;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.ZoneId;
import java.time.ZonedDateTime;

import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.junit.jupiter.api.Test;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.support.CronExpression;

/** 언제 도는지만 본다. 스케줄을 끄고 켜는 것은 ExpiredRefreshTokenCleanupScheduleTest가 맡는다 */
class MeetingAutoEndScheduleTest {

	@Test
	void 자동_종료는_10분마다_돌고_서버_한_대에서만_돈다() throws Exception {
		Scheduled schedule = MeetingAutoEndScheduler.class.getMethod("endOverdueMeetings")
			.getAnnotation(Scheduled.class);
		assertThat(schedule).isNotNull();

		ZonedDateTime onTheHour = ZonedDateTime.of(2027, 1, 4, 17, 0, 0, 0, ZoneId.of("Asia/Seoul"));

		assertThat(CronExpression.parse(schedule.cron()).next(onTheHour)).isEqualTo(onTheHour.plusMinutes(10));
		assertThat(
				MeetingAutoEndScheduler.class.getMethod("endOverdueMeetings").isAnnotationPresent(SchedulerLock.class))
			.isTrue();
	}

}
