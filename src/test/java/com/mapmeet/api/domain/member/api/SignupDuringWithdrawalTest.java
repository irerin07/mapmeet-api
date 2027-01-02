package com.mapmeet.api.domain.member.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import com.jayway.jsonpath.JsonPath;
import com.mapmeet.api.domain.identity.application.CiHasher;
import com.mapmeet.api.domain.identity.application.MockIdentity;
import com.mapmeet.api.domain.identity.infra.MockIdentityVerificationClient;
import com.mapmeet.api.domain.member.application.WithdrawalCompleteService;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.global.common.Gender;
import com.mapmeet.api.support.IntegrationTestSupport;
import com.mapmeet.api.support.LockWaits;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** 탈퇴가 끝나기 전에 같은 사람이 다시 가입하는 경우 */
class SignupDuringWithdrawalTest extends IntegrationTestSupport {

	private static final String PHONE = "01012345678";

	@Autowired
	WithdrawalCompleteService withdrawalCompleteService;

	@Autowired
	MockIdentityVerificationClient identityVerifications;

	@Autowired
	CiHasher ciHasher;

	@Autowired
	JdbcTemplate jdbcTemplate;

	@Autowired
	PlatformTransactionManager transactionManager;

	/** 가입은 같은 CI를 저장하려다 탈퇴를 기다린다. 기다리기 전에만 재가입 제한을 확인하면 탈퇴가 남긴 제한을 놓친다 */
	@Test
	void 탈퇴가_끝나길_기다린_가입도_재가입_제한에_걸려_403이고_회원이_생기지_않는다() throws Exception {
		String ciHash = this.ciHasher.hash("MOCK-CI-" + PHONE);
		Member member = this.fixtures.member((builder) -> builder.ciHash(ciHash));
		this.jdbcTemplate.update(
				"insert into sanction (member_id, type, starts_at, ends_at) values (?, 'RESTRICT_7D', ?, ?)",
				member.getId(), this.clock.now().minusDays(30), this.clock.now().minusDays(23));

		CompletableFuture<MockHttpServletResponse> signup = new TransactionTemplate(this.transactionManager)
			.execute((status) -> {
				this.withdrawalCompleteService.withdraw(member.getId(), member.getPasswordHash());
				CompletableFuture<MockHttpServletResponse> sent = CompletableFuture.supplyAsync(this::signup);
				LockWaits.awaitCount("insert into member", 1);

				return sent;
			});

		MockHttpServletResponse response = signup.get(60, TimeUnit.SECONDS);
		assertThat(response.getStatus()).isEqualTo(403);
		assertThat(JsonPath.<String>read(response.getContentAsString(), "$.error.code")).isEqualTo("REJOIN_RESTRICTED");
		assertThat(this.jdbcTemplate.queryForObject("select count(*) from member where ci_hash = ?", Integer.class,
				ciHash))
			.isZero();
	}

	/**
	 * 넣어 본 회원을 되돌리면, 중복 확인을 기다리던 나머지가 함께 깨어나 서로의 저장을 막고 교착이 난다. 앞선 가입 대신 SQL로 넣었다가 되돌린다
	 */
	@Test
	void 재가입_제한_중이면_가입을_연타해도_모두_403이다() throws Exception {
		this.jdbcTemplate.update(
				"insert into rejoin_restriction (ci_hash, reason, expires_at) values (?, 'SANCTIONED', ?)",
				this.ciHasher.hash("MOCK-CI-" + PHONE), this.clock.now().plusMonths(6));
		Member existing = this.fixtures.member();

		List<CompletableFuture<MockHttpServletResponse>> signups = new TransactionTemplate(this.transactionManager)
			.execute((status) -> {
				this.jdbcTemplate.update("update member set email = 'again@test.dev' where id = ?", existing.getId());
				List<CompletableFuture<MockHttpServletResponse>> sent = List
					.of(CompletableFuture.supplyAsync(this::signup), CompletableFuture.supplyAsync(this::signup));
				settle();
				status.setRollbackOnly();

				return sent;
			});

		for (CompletableFuture<MockHttpServletResponse> signup : signups) {
			MockHttpServletResponse response = signup.get(60, TimeUnit.SECONDS);
			assertThat(JsonPath.<String>read(response.getContentAsString(), "$.error.code"))
				.isEqualTo("REJOIN_RESTRICTED");
		}
	}

	/** 두 가입이 중복 확인 앞에서 멈추거나, 기다리지 않는다면 끝날 때까지 기다린다 */
	private static void settle() {
		try {
			Thread.sleep(1500);
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
		}
	}

	private MockHttpServletResponse signup() {
		String verificationId = this.identityVerifications
			.create(new MockIdentity("홍길동", Gender.MALE, LocalDate.of(1995, 1, 1), PHONE));
		try {
			return this.mockMvc
				.perform(post("/api/auth/signup").contentType(MediaType.APPLICATION_JSON)
					.content(
							"""
									{"identityVerificationId": "%s", "email": "again@test.dev", "password": "password123", "nickname": "다시가입",
									 "agreements": ["TERMS_OF_SERVICE", "PRIVACY_COLLECTION", "CI_RETENTION", "LOCATION_SERVICE"]}"""
								.formatted(verificationId)))
				.andReturn()
				.getResponse();
		}
		catch (Exception ex) {
			throw new IllegalStateException(ex);
		}
	}

}
