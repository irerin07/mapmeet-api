package com.mapmeet.api.domain.member.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.concurrent.atomic.AtomicInteger;

import javax.sql.DataSource;

import com.mapmeet.api.domain.member.application.WithdrawalService;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.support.IntegrationTestSupport;
import com.mapmeet.api.support.TestFixtures;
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

/** 탈퇴가 비밀번호를 비교하는 동안 일어나는 일. 비교는 일부러 느린 계산(bcrypt)이라 그사이 다른 요청이 끼어든다 */
class WithdrawalPasswordCheckTest extends IntegrationTestSupport {

	@Autowired
	WithdrawalService withdrawalService;

	@Autowired
	PasswordEncoder passwordEncoder;

	@Autowired
	DataSource dataSource;

	@Autowired
	JdbcTemplate jdbcTemplate;

	@AfterEach
	void restorePasswordEncoder() {
		usePasswordEncoder(this.passwordEncoder);
	}

	@Test
	void 비밀번호를_비교하는_동안_DB_연결을_쥐지_않는다() throws Exception {
		Member member = this.fixtures.member();
		HikariDataSource pool = this.dataSource.unwrap(HikariDataSource.class);
		AtomicInteger connectionsInUse = new AtomicInteger(-1);
		whileComparing(() -> connectionsInUse.set(pool.getHikariPoolMXBean().getActiveConnections()));

		withdraw(member).andExpect(status().isNoContent());

		assertThat(connectionsInUse).hasValue(0);
	}

	/** 비밀번호를 도둑맞은 회원이 재설정했는데 옛 비밀번호로 낸 탈퇴가 이어지면 계정이 사라진다 */
	@Test
	void 비교하는_사이_비밀번호가_바뀌면_409이고_탈퇴하지_않는다() throws Exception {
		Member member = this.fixtures.member();
		whileComparing(() -> this.jdbcTemplate.update("update member set password_hash = '{noop}changed9' where id = ?",
				member.getId()));

		withdraw(member).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("REQUEST_IN_PROGRESS"));

		assertThat(this.fixtures.find(Member.class, member.getId()).isWithdrawn()).isFalse();
	}

	@Test
	void 비교하는_사이_영구_정지되면_403이고_탈퇴하지_않는다() throws Exception {
		Member member = this.fixtures.member();
		whileComparing(
				() -> this.jdbcTemplate.update("update member set status = 'BANNED' where id = ?", member.getId()));

		withdraw(member).andExpect(status().isForbidden()).andExpect(jsonPath("$.error.code").value("BANNED_MEMBER"));

		assertThat(this.fixtures.find(Member.class, member.getId()).isBanned()).isTrue();
	}

	/** 탈퇴 버튼을 두 번 눌러 겹친 요청 */
	@Test
	void 비교하는_사이_먼저_보낸_탈퇴가_끝나면_401이고_한_번만_탈퇴한다() throws Exception {
		Member member = this.fixtures.member();
		whileComparing(() -> {
			usePasswordEncoder(this.passwordEncoder);
			this.withdrawalService.withdraw(member.getId(), TestFixtures.RAW_PASSWORD);
		});

		withdraw(member).andExpect(status().isUnauthorized());

		assertThat(this.jdbcTemplate.queryForObject("select count(*) from withdrawn_member_archive", Integer.class))
			.isEqualTo(1);
	}

	private ResultActions withdraw(Member member) throws Exception {
		return this.mockMvc.perform(post("/api/me/withdrawal").with(this.auth.as(member))
			.contentType(MediaType.APPLICATION_JSON)
			.content("""
					{"password": "%s"}""".formatted(TestFixtures.RAW_PASSWORD)));
	}

	private void whileComparing(Runnable task) {
		usePasswordEncoder(new InterruptedPasswordEncoder(this.passwordEncoder, task, () -> {
		}));
	}

	/** 빈을 바꾸면(@MockitoSpyBean) 컨텍스트가 새로 떠서 느리므로, 서비스가 쓰는 것만 잠시 바꾼다 */
	private void usePasswordEncoder(PasswordEncoder encoder) {
		ReflectionTestUtils.setField(AopTestUtils.<Object>getTargetObject(this.withdrawalService), "passwordEncoder",
				encoder);
	}

}
