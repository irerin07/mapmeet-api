package com.mapmeet.api.domain.member.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import com.mapmeet.api.domain.identity.application.CiHasher;
import com.mapmeet.api.domain.identity.application.MockIdentity;
import com.mapmeet.api.domain.identity.infra.MockIdentityVerificationClient;
import com.mapmeet.api.domain.member.application.LoginService;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.global.common.Gender;
import com.mapmeet.api.support.IntegrationTestSupport;
import com.mapmeet.api.support.TestFixtures;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** 로그아웃이 같은 회원의 토큰을 모두 지우는 요청과 겹친 경우. 서로 다른 순서로 토큰을 잠그면 교착이 나 한쪽이 409를 받는다 */
class LogoutConcurrencyTest extends IntegrationTestSupport {

	private static final String PHONE = "01012345678";

	@Autowired
	LoginService loginService;

	@Autowired
	MockIdentityVerificationClient identityVerifications;

	@Autowired
	CiHasher ciHasher;

	@Autowired
	JdbcTemplate jdbcTemplate;

	@Autowired
	PlatformTransactionManager transactionManager;

	@Test
	void 비밀번호_재설정과_겹쳐도_둘_다_204이다() throws Exception {
		Member member = memberVerifiedByPhone();
		String refreshToken = login(member);
		String verificationId = this.identityVerifications
			.create(new MockIdentity("홍길동", Gender.MALE, LocalDate.of(1995, 1, 1), PHONE));

		assertBothSucceed(member, () -> send(post("/api/auth/password-reset"), """
				{"identityVerificationId": "%s", "newPassword": "newpassword9"}""".formatted(verificationId)),
				() -> logout(refreshToken));
	}

	@Test
	void 탈퇴와_겹쳐도_둘_다_204이다() throws Exception {
		Member member = memberVerifiedByPhone();
		String refreshToken = login(member);

		assertBothSucceed(member, () -> withdraw(member), () -> logout(refreshToken));
	}

	@Test
	void 먼저_보낸_로그아웃과_탈퇴가_겹쳐도_둘_다_204이다() throws Exception {
		Member member = memberVerifiedByPhone();
		String refreshToken = login(member);

		assertBothSucceed(member, () -> logout(refreshToken), () -> withdraw(member));
	}

	@Test
	void 회원_행을_3초_넘게_기다린_로그아웃은_409이고_다시_보내면_204이다() throws Exception {
		Member member = memberVerifiedByPhone();
		String refreshToken = login(member);

		new TransactionTemplate(this.transactionManager).executeWithoutResult((status) -> {
			this.jdbcTemplate.queryForObject("select id from member where id = ? for update", Long.class,
					member.getId());

			assertThat(CompletableFuture.supplyAsync(() -> logout(refreshToken)).orTimeout(30, TimeUnit.SECONDS).join())
				.isEqualTo(409);
		});

		assertThat(logout(refreshToken)).isEqualTo(204);
	}

	/** 두 요청이 모두 토큰을 지우려는 자리에서 만나도록 토큰 행을 잡아 둔다 */
	private void assertBothSucceed(Member member, Supplier<Integer> first, Supplier<Integer> second) throws Exception {
		List<Long> tokenIds = this.jdbcTemplate.queryForList("select id from refresh_token where member_id = ?",
				Long.class, member.getId());
		List<CompletableFuture<Integer>> responses = new TransactionTemplate(this.transactionManager)
			.execute((status) -> {
				tokenIds.forEach((id) -> this.jdbcTemplate
					.queryForObject("select id from refresh_token where id = ? for update", Long.class, id));
				CompletableFuture<Integer> firstSent = CompletableFuture.supplyAsync(first);
				settle();
				CompletableFuture<Integer> secondSent = CompletableFuture.supplyAsync(second);
				settle();

				return List.of(firstSent, secondSent);
			});

		assertThat(responses.get(0).get(60, TimeUnit.SECONDS)).isEqualTo(204);
		assertThat(responses.get(1).get(60, TimeUnit.SECONDS)).isEqualTo(204);
		assertThat(this.jdbcTemplate.queryForObject("select count(*) from refresh_token where member_id = ?",
				Integer.class, member.getId()))
			.isZero();
	}

	private Member memberVerifiedByPhone() {
		String ciHash = this.ciHasher.hash("MOCK-CI-" + PHONE);

		return this.fixtures.member((builder) -> builder.ciHash(ciHash));
	}

	private String login(Member member) {
		return this.loginService.login(member.getEmail(), TestFixtures.RAW_PASSWORD).refreshToken();
	}

	private int logout(String refreshToken) {
		return send(post("/api/auth/logout"), """
				{"refreshToken": "%s"}""".formatted(refreshToken));
	}

	private int withdraw(Member member) {
		return send(post("/api/me/withdrawal").with(this.auth.as(member)), """
				{"password": "%s"}""".formatted(TestFixtures.RAW_PASSWORD));
	}

	private int send(MockHttpServletRequestBuilder request, String body) {
		try {
			return this.mockMvc.perform(request.contentType(MediaType.APPLICATION_JSON).content(body))
				.andReturn()
				.getResponse()
				.getStatus();
		}
		catch (Exception ex) {
			throw new IllegalStateException(ex);
		}
	}

	/** 먼저 보낸 요청이 잠금 앞에서 멈출 때까지 기다린다 */
	private static void settle() {
		try {
			Thread.sleep(1000);
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
		}
	}

}
