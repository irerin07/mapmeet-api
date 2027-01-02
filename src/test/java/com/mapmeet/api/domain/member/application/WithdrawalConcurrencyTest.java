package com.mapmeet.api.domain.member.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.global.error.ApiException;
import com.mapmeet.api.global.error.ErrorCode;
import com.mapmeet.api.support.IntegrationTestSupport;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** 탈퇴가 같은 회원의 참가 신청과 겹친 경우 */
class WithdrawalConcurrencyTest extends IntegrationTestSupport {

	@Autowired
	WithdrawalCompleteService withdrawalCompleteService;

	@Autowired
	JdbcTemplate jdbcTemplate;

	@Autowired
	PlatformTransactionManager transactionManager;

	/** 신청이 회원 행을 잠그고 참가 행을 넣기 전에 탈퇴가 끼어든다. 회원 행을 잠그기 전에 진행 중 참가를 확인하면 아직 없는 신청을 놓친다 */
	@Test
	void 신청을_처리하는_중에_탈퇴하면_신청이_끝나길_기다렸다가_거부된다() {
		Member member = fixtures.member();
		Meeting meeting = fixtures.meeting(fixtures.member());

		CompletableFuture<Void> withdrawal = new TransactionTemplate(this.transactionManager).execute((status) -> {
			this.jdbcTemplate.queryForObject("select id from member where id = ? for update", Long.class,
					member.getId());
			CompletableFuture<Void> sent = CompletableFuture.runAsync(() -> withdraw(member));
			settle();
			fixtures.requested(meeting, member);

			return sent;
		});

		assertThatThrownBy(() -> withdrawal.orTimeout(30, TimeUnit.SECONDS).join())
			.hasRootCauseInstanceOf(ApiException.class)
			.rootCause()
			.extracting("errorCode")
			.isEqualTo(ErrorCode.WITHDRAW_ACTIVE_MEETING);
		assertThat(fixtures.find(Member.class, member.getId()).isWithdrawn()).isFalse();
	}

	/** 확인하면서 읽은 모임까지 잠그면 모임을 잠근 뒤 회원 행을 기다리는 신청·참가 취소와 서로 기다린다 */
	@Test
	void 탈퇴는_진행_중_참가를_확인하면서_참가했던_모임을_잠그지_않는다() {
		Member member = fixtures.member();
		Meeting meeting = fixtures.meeting(fixtures.member());
		fixtures.approved(meeting, member);
		this.jdbcTemplate.update("update meeting set status = 'ENDED', ended_at = meet_at where id = ?",
				meeting.getId());

		new TransactionTemplate(this.transactionManager).executeWithoutResult((status) -> {
			withdraw(member);

			assertThatCode(() -> lockInOtherTransaction(meeting)).doesNotThrowAnyException();
		});

		assertThat(fixtures.find(Member.class, member.getId()).isWithdrawn()).isTrue();
	}

	/** 신청과 늦은 참가 취소는 모임을 잠근 뒤 회원을 잠근다. 탈퇴가 회원부터 잠그면 서로 기다린다 */
	@Test
	void 마감_지난_신청의_모임을_기다리는_동안_회원을_잠그지_않는다() {
		Member member = fixtures.member();
		Meeting meeting = fixtures.meeting(fixtures.member());
		fixtures.requested(meeting, member);
		clock.set(meeting.getCancelDeadlineAt());

		CompletableFuture<Void> withdrawal = new TransactionTemplate(this.transactionManager).execute((status) -> {
			this.jdbcTemplate.queryForObject("select id from meeting where id = ? for update", Long.class,
					meeting.getId());
			CompletableFuture<Void> sent = CompletableFuture.runAsync(() -> withdraw(member));
			settle();

			assertThat(sent).isNotDone();
			assertThatCode(() -> this.jdbcTemplate
				.queryForObject("select id from member where id = ? for update nowait", Long.class, member.getId()))
				.doesNotThrowAnyException();

			return sent;
		});

		withdrawal.orTimeout(30, TimeUnit.SECONDS).join();
		assertThat(fixtures.find(Member.class, member.getId()).isWithdrawn()).isTrue();
	}

	/** 탈퇴 버튼을 두 번 눌러 둘 다 회원 행 앞에서 만난 경우. 회원을 공유 잠금으로 읽으면 둘이 함께 바꾸려다 교착이 난다 */
	@Test
	void 동시에_온_두_탈퇴는_하나만_되고_나머지는_401이다() {
		Member member = fixtures.member();

		List<CompletableFuture<String>> sent = new TransactionTemplate(this.transactionManager).execute((status) -> {
			this.jdbcTemplate.queryForObject("select id from member where id = ? for share", Long.class,
					member.getId());
			List<CompletableFuture<String>> withdrawals = List.of(
					CompletableFuture.supplyAsync(() -> resultOfWithdrawal(member)),
					CompletableFuture.supplyAsync(() -> resultOfWithdrawal(member)));
			settle();

			return withdrawals;
		});

		assertThat(sent.stream().map((result) -> result.orTimeout(30, TimeUnit.SECONDS).join()))
			.containsExactlyInAnyOrder("탈퇴함", ErrorCode.UNAUTHORIZED.name());
	}

	private String resultOfWithdrawal(Member member) {
		try {
			withdraw(member);
			return "탈퇴함";
		}
		catch (ApiException ex) {
			return ex.errorCode().name();
		}
	}

	/** 다른 연결에서 기다리지 않고 잠가 본다. 이미 잠겨 있으면 바로 실패한다 */
	private void lockInOtherTransaction(Meeting meeting) {
		CompletableFuture
			.runAsync(() -> this.jdbcTemplate.queryForObject("select id from meeting where id = ? for update nowait",
					Long.class, meeting.getId()))
			.orTimeout(30, TimeUnit.SECONDS)
			.join();
	}

	private void withdraw(Member member) {
		this.withdrawalCompleteService.withdraw(member.getId(), member.getPasswordHash());
	}

	/** 탈퇴가 회원 행 앞에서 멈출 때까지 기다린다 */
	private static void settle() {
		try {
			Thread.sleep(1000);
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
		}
	}

}
