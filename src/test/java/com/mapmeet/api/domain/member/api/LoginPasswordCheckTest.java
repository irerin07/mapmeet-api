package com.mapmeet.api.domain.member.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.concurrent.atomic.AtomicInteger;

import javax.sql.DataSource;

import com.mapmeet.api.domain.member.application.LoginService;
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

/** 로그인이 비밀번호를 비교하는 동안 일어나는 일. 비교는 일부러 느린 계산(bcrypt)이라 그사이 다른 요청이 끼어든다 */
class LoginPasswordCheckTest extends IntegrationTestSupport {

	@Autowired
	LoginService loginService;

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

	/** 비교하는 동안 연결을 쥐면 로그인이 몰릴 때 연결이 모자라 상관없는 API까지 느려진다 */
	@Test
	void 비밀번호를_비교하는_동안_DB_연결을_쥐지_않는다() throws Exception {
		Member member = this.fixtures.member();
		HikariDataSource pool = this.dataSource.unwrap(HikariDataSource.class);
		AtomicInteger connectionsInUse = new AtomicInteger(-1);
		whileComparing(() -> connectionsInUse.set(pool.getHikariPoolMXBean().getActiveConnections()));

		login(member.getEmail()).andExpect(status().isOk());

		assertThat(connectionsInUse).hasValue(0);
	}

	@Test
	void 비밀번호를_비교하는_사이_탈퇴하면_401_INVALID_CREDENTIALS이고_토큰이_남지_않는다() throws Exception {
		Member member = this.fixtures.member();
		whileComparing(
				() -> this.jdbcTemplate.update("call withdraw_member(?, '2027-01-04 10:00:00')", member.getId()));

		login(member.getEmail()).andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("INVALID_CREDENTIALS"));

		assertThat(this.jdbcTemplate.queryForObject("select count(*) from refresh_token", Integer.class)).isZero();
	}

	private ResultActions login(String email) throws Exception {
		return this.mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("""
				{"email": "%s", "password": "%s"}""".formatted(email, TestFixtures.RAW_PASSWORD)));
	}

	private void whileComparing(Runnable task) {
		PasswordEncoder real = this.passwordEncoder;
		usePasswordEncoder(new PasswordEncoder() {
			@Override
			public String encode(CharSequence rawPassword) {
				return real.encode(rawPassword);
			}

			@Override
			public boolean matches(CharSequence rawPassword, String encodedPassword) {
				task.run();

				return real.matches(rawPassword, encodedPassword);
			}
		});
	}

	/** 빈을 바꾸면(@MockitoSpyBean) 컨텍스트가 새로 떠서 느리므로, 로그인 서비스가 쓰는 것만 잠시 바꾼다 */
	private void usePasswordEncoder(PasswordEncoder encoder) {
		ReflectionTestUtils.setField(AopTestUtils.<LoginService>getTargetObject(this.loginService), "passwordEncoder",
				encoder);
	}

}
