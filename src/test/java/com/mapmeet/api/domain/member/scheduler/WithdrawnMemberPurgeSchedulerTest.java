package com.mapmeet.api.domain.member.scheduler;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import com.mapmeet.api.domain.member.application.WithdrawalCompleteService;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.support.IntegrationTestSupport;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** 언제 누구를 파기하는지. 무엇을 지우는지는 WithdrawnMemberPurgeTest가 맡는다 */
class WithdrawnMemberPurgeSchedulerTest extends IntegrationTestSupport {

	@Autowired
	WithdrawnMemberPurgeScheduler scheduler;

	@Autowired
	WithdrawalCompleteService withdrawalCompleteService;

	@Autowired
	JdbcTemplate jdbcTemplate;

	@Autowired
	PlatformTransactionManager transactionManager;

	@Test
	void 탈퇴하고_정확히_1년이_된_회원부터_파기한다() {
		LocalDateTime withdrawnAt = this.clock.now();
		Member due = withdrawn();
		this.clock.advance(Duration.ofSeconds(1));
		Member notDue = withdrawn();
		this.clock.set(withdrawnAt.plusYears(1));

		this.scheduler.purgeWithdrawnMembers();

		assertThat(isArchived(due)).isFalse();
		assertThat(isArchived(notDue)).isTrue();
	}

	@Test
	void 다른_요청이_잡고_있는_회원은_건너뛰고_나머지를_파기한_뒤_다음_실행에서_마저_파기한다() {
		Member locked = withdrawn();
		Member next = withdrawn();
		this.clock.set(this.clock.now().plusYears(1));

		new TransactionTemplate(this.transactionManager).executeWithoutResult((status) -> {
			this.jdbcTemplate.queryForObject(
					"select member_id from withdrawn_member_archive where member_id = ? for update", Long.class,
					locked.getId());
			CompletableFuture.runAsync(this.scheduler::purgeWithdrawnMembers).orTimeout(30, TimeUnit.SECONDS).join();
		});

		assertThat(isArchived(locked)).isTrue();
		assertThat(isArchived(next)).isFalse();

		releaseLock();
		this.scheduler.purgeWithdrawnMembers();

		assertThat(isArchived(locked)).isFalse();
	}

	private Member withdrawn() {
		Member member = this.fixtures.member();
		this.withdrawalCompleteService.withdraw(member.getId(), member.getPasswordHash());

		return member;
	}

	private boolean isArchived(Member member) {
		return this.jdbcTemplate.queryForObject("select count(*) from withdrawn_member_archive where member_id = ?",
				Integer.class, member.getId()) == 1;
	}

	/** lockAtLeastFor 동안 쥐고 있는 잠금을 풀어 다음 실행을 흉내 낸다 */
	private void releaseLock() {
		this.jdbcTemplate.update("update shedlock set lock_until = locked_at");
	}

}
