package com.mapmeet.api.domain.member.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import com.mapmeet.api.domain.identity.application.CiHasher;
import com.mapmeet.api.domain.identity.application.MockIdentity;
import com.mapmeet.api.domain.identity.infra.MockIdentityVerificationClient;
import com.mapmeet.api.domain.member.application.LoginService;
import com.mapmeet.api.domain.member.application.PasswordResetService;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.global.common.Gender;
import com.mapmeet.api.support.IntegrationTestSupport;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** 비밀번호 재설정·로그인·토큰 재발급이 같은 회원의 다른 요청과 겹친 경우 */
class PasswordResetConcurrencyTest extends IntegrationTestSupport {

	private static final String PHONE = "01012345678";

	private static final String OLD_PASSWORD = "oldpassword1";

	private static final String NEW_PASSWORD = "newpassword9";

	@Autowired
	LoginService loginService;

	@Autowired
	PasswordResetService passwordResetService;

	@Autowired
	MockIdentityVerificationClient identityVerifications;

	@Autowired
	CiHasher ciHasher;

	@Autowired
	PasswordEncoder passwordEncoder;

	@Autowired
	JdbcTemplate jdbcTemplate;

	@Autowired
	PlatformTransactionManager transactionManager;

	/** 재설정이 회원을 읽은 뒤에 3번째 모임 취소가 개설 금지를 쓴다. 재설정이 읽어 둔 옛 값으로 되돌리면 금지가 사라진다 */
	@Test
	void 재설정하는_사이_걸린_개설_금지가_지워지지_않는다() throws Exception {
		String ciHash = this.ciHasher.hash("MOCK-CI-" + PHONE);
		Member member = this.fixtures.member((builder) -> builder.ciHash(ciHash));
		String verificationId = this.identityVerifications
			.create(new MockIdentity("홍길동", Gender.MALE, LocalDate.of(1995, 1, 1), PHONE));
		LocalDateTime restrictedUntil = this.clock.now().plusHours(24);

		CompletableFuture<Integer> response = new TransactionTemplate(this.transactionManager).execute((status) -> {
			this.jdbcTemplate.queryForObject("select id from member where id = ? for update", Long.class,
					member.getId());
			CompletableFuture<Integer> sent = CompletableFuture.supplyAsync(() -> reset(verificationId));
			settle();
			this.jdbcTemplate.update("update member set create_restricted_until = ? where id = ?", restrictedUntil,
					member.getId());

			return sent;
		});

		assertThat(response.get(60, TimeUnit.SECONDS)).isEqualTo(204);
		Member changed = this.fixtures.find(Member.class, member.getId());
		assertThat(this.passwordEncoder.matches(NEW_PASSWORD, changed.getPasswordHash())).isTrue();
		assertThat(changed.getCreateRestrictedUntil()).isEqualTo(restrictedUntil);
	}

	/** 로그인이 옛 비밀번호를 확인하고 토큰을 저장하기 전에 재설정이 끝난다. 그 로그인이 성공하면 모든 기기 로그아웃이 깨진다 */
	@Test
	void 옛_비밀번호를_확인한_로그인이_끝나기_전에_재설정되면_401이고_토큰이_남지_않는다() throws Exception {
		String ciHash = this.ciHasher.hash("MOCK-CI-" + PHONE);
		String oldPasswordHash = this.passwordEncoder.encode(OLD_PASSWORD);
		Member member = this.fixtures.member((builder) -> builder.ciHash(ciHash).passwordHash(oldPasswordHash));
		String verificationId = this.identityVerifications
			.create(new MockIdentity("홍길동", Gender.MALE, LocalDate.of(1995, 1, 1), PHONE));

		CompletableFuture<Integer> response = new TransactionTemplate(this.transactionManager).execute((status) -> {
			this.jdbcTemplate.queryForObject("select id from member where id = ? for update", Long.class,
					member.getId());
			CompletableFuture<Integer> sent = CompletableFuture.supplyAsync(() -> login(member.getEmail()));
			settle();
			this.passwordResetService.reset(verificationId, NEW_PASSWORD);

			return sent;
		});

		assertThat(response.get(60, TimeUnit.SECONDS)).isEqualTo(401);
		assertThat(this.jdbcTemplate.queryForObject("select count(*) from refresh_token where member_id = ?",
				Integer.class, member.getId()))
			.isZero();
	}

	/** 재설정은 회원 → 토큰 순으로 잠근다. 재발급이 토큰을 먼저 잠그고 회원을 기다리면 서로 기다리다 한쪽이 실패한다 */
	@Test
	void 재발급과_겹쳐도_교착_없이_재설정되고_토큰이_남지_않는다() throws Exception {
		String ciHash = this.ciHasher.hash("MOCK-CI-" + PHONE);
		String oldPasswordHash = this.passwordEncoder.encode(OLD_PASSWORD);
		Member member = this.fixtures.member((builder) -> builder.ciHash(ciHash).passwordHash(oldPasswordHash));
		String refreshToken = this.loginService.login(member.getEmail(), OLD_PASSWORD).refreshToken();
		String verificationId = this.identityVerifications
			.create(new MockIdentity("홍길동", Gender.MALE, LocalDate.of(1995, 1, 1), PHONE));

		CompletableFuture<Integer> response = new TransactionTemplate(this.transactionManager).execute((status) -> {
			this.jdbcTemplate.queryForObject("select id from member where id = ? for update", Long.class,
					member.getId());
			CompletableFuture<Integer> sent = CompletableFuture.supplyAsync(() -> refresh(refreshToken));
			settle();
			this.passwordResetService.reset(verificationId, NEW_PASSWORD);

			return sent;
		});

		assertThat(response.get(60, TimeUnit.SECONDS)).isEqualTo(401);
		assertThat(this.jdbcTemplate.queryForObject("select count(*) from refresh_token where member_id = ?",
				Integer.class, member.getId()))
			.isZero();
	}

	/** 이미 쓴 토큰이 다시 오면 묶음을 지운다. 이때도 회원 → 토큰 순으로 잠가야 같은 토큰을 지우는 재설정과 교착이 나지 않는다 */
	@Test
	void 재사용_감지와_겹쳐도_교착_없이_재설정되고_재발급은_401이다() throws Exception {
		String ciHash = this.ciHasher.hash("MOCK-CI-" + PHONE);
		String oldPasswordHash = this.passwordEncoder.encode(OLD_PASSWORD);
		Member member = this.fixtures.member((builder) -> builder.ciHash(ciHash).passwordHash(oldPasswordHash));
		String usedToken = this.loginService.login(member.getEmail(), OLD_PASSWORD).refreshToken();
		assertThat(refresh(usedToken)).isEqualTo(200);
		List<Long> tokenIds = this.jdbcTemplate.queryForList("select id from refresh_token where member_id = ?",
				Long.class, member.getId());
		String verificationId = this.identityVerifications
			.create(new MockIdentity("홍길동", Gender.MALE, LocalDate.of(1995, 1, 1), PHONE));

		List<CompletableFuture<Integer>> responses = new TransactionTemplate(this.transactionManager)
			.execute((status) -> {
				// 두 요청이 모두 토큰을 지우려는 자리에서 만나도록 토큰 행을 잡아 둔다
				tokenIds.forEach((id) -> this.jdbcTemplate
					.queryForObject("select id from refresh_token where id = ? for update", Long.class, id));
				CompletableFuture<Integer> reset = CompletableFuture.supplyAsync(() -> reset(verificationId));
				settle();
				CompletableFuture<Integer> reused = CompletableFuture.supplyAsync(() -> refresh(usedToken));
				settle();

				return List.of(reset, reused);
			});

		assertThat(responses.get(0).get(60, TimeUnit.SECONDS)).isEqualTo(204);
		assertThat(responses.get(1).get(60, TimeUnit.SECONDS)).isEqualTo(401);
		assertThat(this.jdbcTemplate.queryForObject("select count(*) from refresh_token where member_id = ?",
				Integer.class, member.getId()))
			.isZero();
	}

	/** 참가 신청처럼 회원이 그대로인지만 지키는 요청과는 겹쳐도 된다 */
	@Test
	void 로그인은_회원을_바꾸지_않는_다른_요청을_기다리지_않는다() {
		String passwordHash = this.passwordEncoder.encode(OLD_PASSWORD);
		Member member = this.fixtures.member((builder) -> builder.passwordHash(passwordHash));

		int response = new TransactionTemplate(this.transactionManager).execute((status) -> {
			this.jdbcTemplate.queryForObject("select id from member where id = ? for share", Long.class,
					member.getId());

			return CompletableFuture.supplyAsync(() -> login(member.getEmail())).orTimeout(30, TimeUnit.SECONDS).join();
		});

		assertThat(response).isEqualTo(200);
	}

	/** 409로 답해도 커밋하는 트랜잭션(noRollbackFor)이라, 잠금 대기 실패가 500이 되지 않고 토큰도 그대로여야 한다 */
	@Test
	void 회원_행을_3초_넘게_기다린_재발급은_409이고_같은_토큰으로_다시_보내면_200이다() {
		String oldPasswordHash = this.passwordEncoder.encode(OLD_PASSWORD);
		Member member = this.fixtures.member((builder) -> builder.passwordHash(oldPasswordHash));
		String refreshToken = this.loginService.login(member.getEmail(), OLD_PASSWORD).refreshToken();

		new TransactionTemplate(this.transactionManager).executeWithoutResult((status) -> {
			this.jdbcTemplate.queryForObject("select id from member where id = ? for update", Long.class,
					member.getId());
			long startedAt = System.nanoTime();
			int response = CompletableFuture.supplyAsync(() -> refresh(refreshToken)).join();
			long elapsedSeconds = TimeUnit.NANOSECONDS.toSeconds(System.nanoTime() - startedAt);

			assertThat(response).isEqualTo(409);
			assertThat(elapsedSeconds).isBetween(2L, 10L);
		});

		assertThat(refresh(refreshToken)).isEqualTo(200);
	}

	@Test
	void 로그인과_재발급을_처리하는_사이_영구_정지되면_403이고_새_토큰이_생기지_않는다() throws Exception {
		String oldPasswordHash = this.passwordEncoder.encode(OLD_PASSWORD);
		Member member = this.fixtures.member((builder) -> builder.passwordHash(oldPasswordHash));
		String refreshToken = this.loginService.login(member.getEmail(), OLD_PASSWORD).refreshToken();

		List<CompletableFuture<Integer>> responses = new TransactionTemplate(this.transactionManager)
			.execute((status) -> {
				this.jdbcTemplate.queryForObject("select id from member where id = ? for update", Long.class,
						member.getId());
				CompletableFuture<Integer> login = CompletableFuture.supplyAsync(() -> login(member.getEmail()));
				CompletableFuture<Integer> refreshed = CompletableFuture.supplyAsync(() -> refresh(refreshToken));
				settle();
				this.jdbcTemplate.update("update member set status = 'BANNED' where id = ?", member.getId());

				return List.of(login, refreshed);
			});

		assertThat(responses.get(0).get(60, TimeUnit.SECONDS)).isEqualTo(403);
		assertThat(responses.get(1).get(60, TimeUnit.SECONDS)).isEqualTo(403);
		assertThat(this.jdbcTemplate.queryForObject("select count(*) from refresh_token where member_id = ?",
				Integer.class, member.getId()))
			.isEqualTo(1);
	}

	private int login(String email) {
		return send("/api/auth/login", """
				{"email": "%s", "password": "%s"}""".formatted(email, OLD_PASSWORD));
	}

	private int refresh(String refreshToken) {
		return send("/api/auth/refresh", """
				{"refreshToken": "%s"}""".formatted(refreshToken));
	}

	private int send(String path, String body) {
		try {
			return this.mockMvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body))
				.andReturn()
				.getResponse()
				.getStatus();
		}
		catch (Exception ex) {
			throw new IllegalStateException(ex);
		}
	}

	/** 먼저 보낸 요청이 회원을 읽고 저장하려다 잠금 앞에서 멈출 때까지 기다린다 */
	private static void settle() {
		try {
			Thread.sleep(1000);
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
		}
	}

	private int reset(String verificationId) {
		try {
			return this.mockMvc
				.perform(post("/api/auth/password-reset").contentType(MediaType.APPLICATION_JSON)
					.content("""
							{"identityVerificationId": "%s", "newPassword": "%s"}""".formatted(verificationId,
							NEW_PASSWORD)))
				.andReturn()
				.getResponse()
				.getStatus();
		}
		catch (Exception ex) {
			throw new IllegalStateException(ex);
		}
	}

}
