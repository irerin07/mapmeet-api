package com.mapmeet.api.domain.member.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import com.mapmeet.api.domain.member.repository.RejoinRestrictionRepository;
import com.mapmeet.api.support.IntegrationTestSupport;
import com.mapmeet.api.support.LockWaits;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** 끝난 재가입 제한을 지우는 주기 작업이, 같은 사람의 제한을 다시 남기는 탈퇴와 겹친 경우 */
class RejoinRestrictionCleanupLockTest extends IntegrationTestSupport {

	private static final String CI_HASH = "a".repeat(64);

	@Autowired
	EndedRejoinRestrictionCleanupService cleanupService;

	@Autowired
	RejoinRestrictionRepository rejoinRestrictionRepository;

	@Autowired
	JdbcTemplate jdbcTemplate;

	@Autowired
	PlatformTransactionManager transactionManager;

	/** 둘이 기본 키와 CI 해시 인덱스를 반대 순서로 잠그면 서로 기다린다. 기본 키를 잡아 두어 둘 다 중간에서 멈추게 한다 */
	@Test
	void 정리와_탈퇴가_같은_제한에서_만나도_둘_다_끝나고_새_제한이_남는다() throws Exception {
		this.jdbcTemplate.update(
				"insert into rejoin_restriction (ci_hash, reason, expires_at) values (?, 'SANCTIONED', ?)", CI_HASH,
				this.clock.now().minusDays(1));
		Long id = this.jdbcTemplate.queryForObject("select id from rejoin_restriction", Long.class);

		List<CompletableFuture<Void>> sent = new TransactionTemplate(this.transactionManager).execute((status) -> {
			this.jdbcTemplate.queryForObject("select id from rejoin_restriction where id = ? for update", Long.class,
					id);
			CompletableFuture<Void> cleanup = CompletableFuture.runAsync(this.cleanupService::deleteEnded);
			LockWaits.awaitCount("delete", 1);
			CompletableFuture<Void> withdrawal = CompletableFuture.runAsync(this::restrictAgain);
			LockWaits.awaitCount("insert into rejoin_restriction", 1);

			return List.of(cleanup, withdrawal);
		});

		for (CompletableFuture<Void> request : sent) {
			request.get(30, TimeUnit.SECONDS);
		}
		assertThat(
				this.rejoinRestrictionRepository.existsByCiHashAndExpiresAtAfter(CI_HASH, this.clock.now().plusDays(1)))
			.isTrue();
	}

	/** 지우면 탈퇴가 방금 남긴 제한이 없어져 바로 다시 가입할 수 있다 */
	@Test
	void 정리가_찾은_뒤_다시_제한되면_지우지_않는다() throws Exception {
		this.jdbcTemplate.update(
				"insert into rejoin_restriction (ci_hash, reason, expires_at) values (?, 'SANCTIONED', ?)", CI_HASH,
				this.clock.now().minusDays(1));

		CompletableFuture<Integer> cleanup = new TransactionTemplate(this.transactionManager).execute((status) -> {
			this.rejoinRestrictionRepository.saveOrExtend(CI_HASH, "SANCTIONED", this.clock.now().plusYears(1));
			CompletableFuture<Integer> sent = CompletableFuture.supplyAsync(this.cleanupService::deleteEnded);
			LockWaits.awaitCount("delete", 1);

			return sent;
		});

		assertThat(cleanup.get(30, TimeUnit.SECONDS)).isZero();
		assertThat(
				this.rejoinRestrictionRepository.existsByCiHashAndExpiresAtAfter(CI_HASH, this.clock.now().plusDays(1)))
			.isTrue();
	}

	/** 전체를 한 번에 커밋하면 한 건이 실패할 때 지운 것이 모두 되돌아가고, 지운 자리의 잠금도 끝까지 쥔다 */
	@Test
	void 한_건을_기다리는_동안_앞서_지운_것은_이미_커밋돼_있다() throws Exception {
		String waiting = "b".repeat(64);
		for (String ciHash : List.of(CI_HASH, waiting)) {
			this.jdbcTemplate.update(
					"insert into rejoin_restriction (ci_hash, reason, expires_at) values (?, 'SANCTIONED', ?)", ciHash,
					this.clock.now().minusDays(1));
		}

		CompletableFuture<Integer> cleanup = new TransactionTemplate(this.transactionManager).execute((status) -> {
			this.jdbcTemplate.queryForObject("select id from rejoin_restriction where ci_hash = ? for update",
					Long.class, waiting);
			CompletableFuture<Integer> sent = CompletableFuture.supplyAsync(this.cleanupService::deleteEnded);
			LockWaits.awaitCount("delete", 1);

			assertThat(CompletableFuture
				.supplyAsync(
						() -> this.jdbcTemplate.queryForList("select ci_hash from rejoin_restriction", String.class))
				.join()).containsExactly(waiting);

			return sent;
		});

		assertThat(cleanup.get(30, TimeUnit.SECONDS)).isEqualTo(2);
	}

	private void restrictAgain() {
		new TransactionTemplate(this.transactionManager)
			.executeWithoutResult((status) -> this.rejoinRestrictionRepository.saveOrExtend(CI_HASH, "SANCTIONED",
					this.clock.now().plusYears(1)));
	}

}
