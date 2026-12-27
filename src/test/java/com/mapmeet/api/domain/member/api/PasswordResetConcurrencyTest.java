package com.mapmeet.api.domain.member.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import com.mapmeet.api.domain.identity.application.CiHasher;
import com.mapmeet.api.domain.identity.application.MockIdentity;
import com.mapmeet.api.domain.identity.infra.MockIdentityVerificationClient;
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

/** 비밀번호를 재설정하는 사이 다른 요청이 같은 회원의 다른 값을 바꾼 경우 */
class PasswordResetConcurrencyTest extends IntegrationTestSupport {

	private static final String PHONE = "01012345678";

	private static final String NEW_PASSWORD = "newpassword9";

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

	/** 재설정이 회원을 읽고 저장하려다 잠금 앞에서 멈출 때까지 기다린다. 잠금 대기 한도(3초)보다 짧아야 한다 */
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
