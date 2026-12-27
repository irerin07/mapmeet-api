package com.mapmeet.api.domain.meeting.scheduler;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.MeetingStatus;
import com.mapmeet.api.support.IntegrationTestSupport;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** 어떤 모임을 종료할지의 경계값은 AutoEndQueryTest가 맡는다. 여기서는 작업이 실제로 종료하는지와 다시 돌았을 때를 본다 */
class MeetingAutoEndSchedulerTest extends IntegrationTestSupport {

	@Autowired
	MeetingAutoEndScheduler scheduler;

	@Autowired
	JdbcTemplate jdbcTemplate;

	@Autowired
	PlatformTransactionManager transactionManager;

	@Test
	void 집합_48시간_뒤에_작업이_돌면_종료되고_다시_돌아도_종료_시각은_그대로다() {
		Meeting meeting = fixtures.meeting(fixtures.member());
		LocalDateTime endAt = meeting.getMeetAt().plusHours(48);
		clock.set(endAt);

		this.scheduler.endOverdueMeetings();
		clock.advance(Duration.ofMinutes(10));
		releaseLock();
		this.scheduler.endOverdueMeetings();

		Meeting ended = fixtures.find(Meeting.class, meeting.getId());
		assertThat(ended.getStatus()).isEqualTo(MeetingStatus.ENDED);
		assertThat(ended.getEndedAt()).isEqualTo(endAt);
	}

	@Test
	void 다른_요청이_잡고_있는_모임은_건너뛰고_나머지를_종료한_뒤_다음_실행에서_마저_종료한다() {
		Meeting locked = fixtures.meeting(fixtures.member());
		Meeting next = fixtures.meeting(fixtures.member());
		clock.set(locked.getMeetAt().plusHours(48));

		new TransactionTemplate(this.transactionManager).executeWithoutResult((status) -> {
			this.jdbcTemplate.queryForObject("select id from meeting where id = ? for update", Long.class,
					locked.getId());
			CompletableFuture.runAsync(this.scheduler::endOverdueMeetings).orTimeout(30, TimeUnit.SECONDS).join();
		});

		assertThat(statusOf(locked)).isEqualTo(MeetingStatus.RECRUITING);
		assertThat(statusOf(next)).isEqualTo(MeetingStatus.ENDED);

		releaseLock();
		this.scheduler.endOverdueMeetings();

		assertThat(statusOf(locked)).isEqualTo(MeetingStatus.ENDED);
	}

	private MeetingStatus statusOf(Meeting meeting) {
		return fixtures.find(Meeting.class, meeting.getId()).getStatus();
	}

	/** lockAtLeastFor 동안 쥐고 있는 잠금을 풀어 다음 실행을 흉내 낸다 */
	private void releaseLock() {
		this.jdbcTemplate.update("update shedlock set lock_until = locked_at");
	}

}
