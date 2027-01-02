package com.mapmeet.api.domain.member.scheduler;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;

import com.mapmeet.api.support.IntegrationTestSupport;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.support.CronExpression;

/** 제한이 끝나면 CI 해시를 더 보관할 까닭이 없어 지운다 */
class EndedRejoinRestrictionCleanupSchedulerTest extends IntegrationTestSupport {

	@Autowired
	EndedRejoinRestrictionCleanupScheduler scheduler;

	@Autowired
	JdbcTemplate jdbcTemplate;

	/** 가입은 종료 시각이 지금보다 뒤인 제한만 막는다. 그래서 종료 시각이 된 것부터 지운다 */
	@Test
	void 종료_시각이_된_재가입_제한만_지운다() {
		LocalDateTime now = this.clock.now();
		restriction("a", now.minusDays(1));
		restriction("b", now);
		restriction("c", now.plusSeconds(1));

		this.scheduler.deleteEndedRejoinRestrictions();

		assertThat(this.jdbcTemplate.queryForList("select ci_hash from rejoin_restriction", String.class))
			.containsExactly("c".repeat(64));
	}

	@Test
	void 매일_한국_시간_새벽_4시_20분에_서버_한_대에서만_돈다() throws Exception {
		Scheduled schedule = EndedRejoinRestrictionCleanupScheduler.class.getMethod("deleteEndedRejoinRestrictions")
			.getAnnotation(Scheduled.class);
		assertThat(schedule).isNotNull();

		ZonedDateTime next = CronExpression.parse(schedule.cron())
			.next(ZonedDateTime.of(2027, 1, 4, 4, 20, 0, 0, ZoneId.of(schedule.zone())));

		assertThat(next).isEqualTo(ZonedDateTime.of(2027, 1, 5, 4, 20, 0, 0, ZoneId.of("Asia/Seoul")));
		assertThat(EndedRejoinRestrictionCleanupScheduler.class.getMethod("deleteEndedRejoinRestrictions")
			.isAnnotationPresent(SchedulerLock.class)).isTrue();
	}

	private void restriction(String hashDigit, LocalDateTime expiresAt) {
		this.jdbcTemplate.update(
				"insert into rejoin_restriction (ci_hash, reason, expires_at) values (?, 'SANCTIONED', ?)",
				hashDigit.repeat(64), expiresAt);
	}

}
