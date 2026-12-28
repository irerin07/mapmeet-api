package com.mapmeet.api.domain.member.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import javax.sql.DataSource;

import com.mapmeet.api.domain.identity.application.CiHasher;
import com.mapmeet.api.domain.identity.application.MockIdentity;
import com.mapmeet.api.domain.identity.infra.MockIdentityVerificationClient;
import com.mapmeet.api.domain.member.application.PasswordResetService;
import com.mapmeet.api.domain.member.application.SignupService;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.global.common.Gender;
import com.mapmeet.api.support.IntegrationTestSupport;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.AopTestUtils;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.ResultActions;

/** 가입과 비밀번호 재설정이 비밀번호 해시를 계산하는 동안 일어나는 일. 해시는 일부러 느린 계산(bcrypt)이라 그사이 다른 요청이 끼어든다 */
class PasswordHashingTest extends IntegrationTestSupport {

	private static final String PHONE = "01012345678";

	@Autowired
	SignupService signupService;

	@Autowired
	PasswordResetService passwordResetService;

	@Autowired
	MockIdentityVerificationClient identityVerifications;

	@Autowired
	PasswordEncoder passwordEncoder;

	@Autowired
	CiHasher ciHasher;

	@Autowired
	DataSource dataSource;

	@Autowired
	JdbcTemplate jdbcTemplate;

	@AfterEach
	void restorePasswordEncoder() {
		usePasswordEncoder(this.passwordEncoder);
	}

	/** 해시를 계산하는 동안 연결을 쥐면 가입이 몰릴 때 연결이 모자라 상관없는 API까지 느려진다 */
	@Test
	void 가입할_때_비밀번호_해시를_계산하는_동안_DB_연결을_쥐지_않는다() throws Exception {
		AtomicInteger connectionsInUse = countConnectionsWhileHashing();

		signup().andExpect(status().isCreated());

		assertThat(connectionsInUse).hasValue(0);
	}

	/** 같은 사람이 탈퇴하면서 재가입 제한이 걸린다. 해시를 계산하기 전에만 확인하면 제한된 사람이 가입된다 */
	@Test
	void 가입할_때_비밀번호_해시를_계산하는_사이_재가입이_제한되면_403이고_회원이_생기지_않는다() throws Exception {
		String ciHash = this.ciHasher.hash("MOCK-CI-" + PHONE);
		whileHashing(() -> this.jdbcTemplate.update(
				"insert into rejoin_restriction (ci_hash, reason, expires_at) values (?, 'SANCTIONED', ?)", ciHash,
				this.clock.now().plusYears(1)));

		signup().andExpect(status().isForbidden()).andExpect(jsonPath("$.error.code").value("REJOIN_RESTRICTED"));

		assertThat(this.jdbcTemplate.queryForObject("select count(*) from member", Integer.class)).isZero();
	}

	@Test
	void 재설정할_때_비밀번호_해시를_계산하는_동안_DB_연결을_쥐지_않는다() throws Exception {
		memberVerifiedByPhone();
		AtomicInteger connectionsInUse = countConnectionsWhileHashing();

		reset().andExpect(status().isNoContent());

		assertThat(connectionsInUse).hasValue(0);
	}

	/** 탈퇴할 때 비운 비밀번호를 다시 저장하면 지우기로 한 정보가 남는다 */
	@Test
	void 재설정할_때_비밀번호_해시를_계산하는_사이_탈퇴하면_404이고_비밀번호가_다시_저장되지_않는다() throws Exception {
		Member member = memberVerifiedByPhone();
		whileEncoding(() -> this.jdbcTemplate.update("call withdraw_member(?, ?)", member.getId(), this.clock.now()));

		reset().andExpect(status().isNotFound()).andExpect(jsonPath("$.error.code").value("MEMBER_NOT_FOUND"));

		assertThat(this.fixtures.find(Member.class, member.getId()).getPasswordHash()).isNull();
	}

	@Test
	void 재설정할_때_비밀번호_해시를_계산하는_사이_영구_정지되면_403이고_비밀번호가_바뀌지_않는다() throws Exception {
		Member member = memberVerifiedByPhone();
		whileEncoding(
				() -> this.jdbcTemplate.update("update member set status = 'BANNED' where id = ?", member.getId()));

		reset().andExpect(status().isForbidden()).andExpect(jsonPath("$.error.code").value("BANNED_MEMBER"));

		assertThat(this.fixtures.find(Member.class, member.getId()).getPasswordHash())
			.isEqualTo(member.getPasswordHash());
	}

	/** 나중에 끝난 쪽이 덮어쓰면, 먼저 204를 받은 사람이 새 비밀번호로 로그인하지 못한다 */
	@Test
	void 재설정할_때_비밀번호_해시를_계산하는_사이_다른_재설정이_끝나면_409이고_먼저_바꾼_비밀번호가_남는다() throws Exception {
		Member member = memberVerifiedByPhone();
		String firstPasswordHash = this.passwordEncoder.encode("firstpassword9");
		whileEncoding(() -> this.jdbcTemplate.update("update member set password_hash = ? where id = ?",
				firstPasswordHash, member.getId()));

		reset().andExpect(status().isConflict()).andExpect(jsonPath("$.error.code").value("REQUEST_IN_PROGRESS"));

		assertThat(this.fixtures.find(Member.class, member.getId()).getPasswordHash()).isEqualTo(firstPasswordHash);
	}

	private Member memberVerifiedByPhone() {
		String ciHash = this.ciHasher.hash("MOCK-CI-" + PHONE);
		return this.fixtures.member((builder) -> builder.ciHash(ciHash));
	}

	private ResultActions reset() throws Exception {
		return this.mockMvc.perform(post("/api/auth/password-reset").contentType(MediaType.APPLICATION_JSON).content("""
				{"identityVerificationId": "%s", "newPassword": "newpassword9"}""".formatted(verification())));
	}

	private ResultActions signup() throws Exception {
		return this.mockMvc.perform(post("/api/auth/signup").contentType(MediaType.APPLICATION_JSON)
			.content(
					"""
							{"identityVerificationId": "%s", "email": "andy@test.dev", "password": "password123", "nickname": "앤디",
							 "agreements": ["TERMS_OF_SERVICE", "PRIVACY_COLLECTION", "CI_RETENTION", "LOCATION_SERVICE"]}"""
						.formatted(verification())));
	}

	private String verification() {
		return this.identityVerifications.create(new MockIdentity("홍길동", Gender.MALE, LocalDate.of(1995, 1, 1), PHONE));
	}

	/** 해시를 계산하거나 비교할 때마다 사용 중인 연결을 세어 가장 큰 값을 남긴다. 한 번도 계산하지 않으면 -1 */
	private AtomicInteger countConnectionsWhileHashing() throws Exception {
		HikariDataSource pool = this.dataSource.unwrap(HikariDataSource.class);
		AtomicInteger connectionsInUse = new AtomicInteger(-1);
		whileHashing(
				() -> connectionsInUse.accumulateAndGet(pool.getHikariPoolMXBean().getActiveConnections(), Math::max));

		return connectionsInUse;
	}

	private void whileHashing(Runnable task) {
		usePasswordEncoder(new InterruptedPasswordEncoder(this.passwordEncoder, task, task));
	}

	/** 비교가 끝난 뒤 새 비밀번호의 해시를 계산할 때만 끼어든다 */
	private void whileEncoding(Runnable task) {
		usePasswordEncoder(new InterruptedPasswordEncoder(this.passwordEncoder, () -> {
		}, task));
	}

	/** 빈을 바꾸면(@MockitoSpyBean) 컨텍스트가 새로 떠서 느리므로, 서비스가 쓰는 것만 잠시 바꾼다 */
	private void usePasswordEncoder(PasswordEncoder encoder) {
		for (Object service : List.of(this.signupService, this.passwordResetService)) {
			ReflectionTestUtils.setField(AopTestUtils.<Object>getTargetObject(service), "passwordEncoder", encoder);
		}
	}

}
