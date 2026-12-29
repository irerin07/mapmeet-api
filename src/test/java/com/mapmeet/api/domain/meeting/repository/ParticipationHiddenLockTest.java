package com.mapmeet.api.domain.meeting.repository;

import static org.assertj.core.api.Assertions.assertThatCode;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import com.mapmeet.api.domain.meeting.domain.Participation;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.support.IntegrationTestSupport;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 참가 상태만 바꾸는데 DB가 회원 행까지 잠그면, 모임을 잠근 요청과 회원을 잠근 요청이 서로 기다린다. 외래 키가 상태에 따라 바뀌는 인덱스를 쓰면 다시
 * 잠그므로, 참가 인덱스를 바꿀 때 이 테스트가 막는다
 */
class ParticipationHiddenLockTest extends IntegrationTestSupport {

	@Autowired
	JdbcTemplate jdbcTemplate;

	@Autowired
	PlatformTransactionManager transactionManager;

	@ParameterizedTest
	@ValueSource(strings = { "REJECTED", "APPROVED", "CANCELED" })
	void 참가_상태를_바꾸는_동안_신청자의_회원_행을_잠그지_않는다(String status) {
		Member applicant = fixtures.member();
		Participation participation = fixtures.requested(fixtures.meeting(fixtures.member()), applicant);

		new TransactionTemplate(this.transactionManager).executeWithoutResult((transaction) -> {
			this.jdbcTemplate.update("update participation set status = ? where id = ?", status, participation.getId());

			assertThatCode(() -> lockInOtherTransaction(applicant)).doesNotThrowAnyException();
		});
	}

	/** 다른 연결에서 기다리지 않고 잠가 본다. 이미 잠겨 있으면 바로 실패한다 */
	private void lockInOtherTransaction(Member member) {
		CompletableFuture
			.runAsync(() -> this.jdbcTemplate.queryForObject("select id from member where id = ? for update nowait",
					Long.class, member.getId()))
			.orTimeout(30, TimeUnit.SECONDS)
			.join();
	}

}
