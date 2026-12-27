package com.mapmeet.api.domain.meeting.scheduler;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.Participation;
import com.mapmeet.api.domain.meeting.domain.ParticipationStatus;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.support.IntegrationTestSupport;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 무엇을 거절할지의 경계값은 OverdueApplicationQueryTest가 맡는다. 여기서는 작업이 실제로 거절하는지(배선)와 다시 돌았을 때를 본다
 */
class ApplicationAutoRejectSchedulerTest extends IntegrationTestSupport {

	@Autowired
	ApplicationAutoRejectScheduler scheduler;

	@Autowired
	JdbcTemplate jdbcTemplate;

	@Autowired
	PlatformTransactionManager transactionManager;

	@Test
	void 신청_마감_시각에_작업이_돌면_승인_대기_신청만_자동_거절되고_다시_돌아도_그대로다() {
		Meeting meeting = fixtures.meeting(fixtures.member());
		Participation pending = fixtures.requested(meeting, fixtures.member());
		Participation approved = fixtures.approved(meeting, fixtures.member());
		LocalDateTime deadline = meeting.getCancelDeadlineAt();
		clock.set(deadline);

		this.scheduler.rejectOverdueApplications();
		clock.advance(Duration.ofMinutes(1));
		releaseLock();
		this.scheduler.rejectOverdueApplications();

		Participation rejected = fixtures.find(Participation.class, pending.getId());
		assertThat(rejected.getStatus()).isEqualTo(ParticipationStatus.REJECTED);
		assertThat(rejected.isAutoRejected()).isTrue();
		assertThat(rejected.getDecidedAt()).isEqualTo(deadline);
		assertThat(fixtures.find(Participation.class, approved.getId()).getStatus())
			.isEqualTo(ParticipationStatus.APPROVED);
		assertThat(fixtures.find(Meeting.class, meeting.getId()).getApprovedCount()).isEqualTo(2);
	}

	@Test
	void 다른_요청이_잡고_있는_신청은_건너뛰고_나머지를_거절한_뒤_다음_실행에서_마저_거절한다() {
		Meeting meeting = fixtures.meeting(fixtures.member());
		Member busy = fixtures.member();
		Participation locked = fixtures.requested(meeting, busy);
		Participation next = fixtures.requested(meeting, fixtures.member());
		clock.set(meeting.getCancelDeadlineAt());

		new TransactionTemplate(this.transactionManager).executeWithoutResult((status) -> {
			this.jdbcTemplate.queryForObject("select id from member where id = ? for update", Long.class, busy.getId());
			runInOtherThread();
		});

		assertThat(statusOf(locked)).isEqualTo(ParticipationStatus.REQUESTED);
		assertThat(statusOf(next)).isEqualTo(ParticipationStatus.REJECTED);

		releaseLock();
		this.scheduler.rejectOverdueApplications();

		assertThat(statusOf(locked)).isEqualTo(ParticipationStatus.REJECTED);
	}

	/** 잠금을 쥔 트랜잭션과 다른 연결에서 돌게 한다 */
	private void runInOtherThread() {
		CompletableFuture.runAsync(this.scheduler::rejectOverdueApplications).orTimeout(30, TimeUnit.SECONDS).join();
	}

	private ParticipationStatus statusOf(Participation participation) {
		return fixtures.find(Participation.class, participation.getId()).getStatus();
	}

	/** lockAtLeastFor 동안 쥐고 있는 잠금을 풀어 다음 실행을 흉내 낸다 */
	private void releaseLock() {
		this.jdbcTemplate.update("update shedlock set lock_until = locked_at");
	}

}
