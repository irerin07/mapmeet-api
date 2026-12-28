package com.mapmeet.api.domain.member.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicInteger;

import javax.sql.DataSource;

import com.mapmeet.api.domain.identity.application.MockIdentity;
import com.mapmeet.api.domain.identity.infra.MockIdentityVerificationClient;
import com.mapmeet.api.domain.member.application.SignupService;
import com.mapmeet.api.global.common.Gender;
import com.mapmeet.api.support.IntegrationTestSupport;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.AopTestUtils;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.ResultActions;

/** 가입이 비밀번호 해시를 계산하는 동안 일어나는 일. 해시는 일부러 느린 계산(bcrypt)이라 그사이 다른 요청이 끼어든다 */
class PasswordHashingTest extends IntegrationTestSupport {

	private static final String PHONE = "01012345678";

	@Autowired
	SignupService signupService;

	@Autowired
	MockIdentityVerificationClient identityVerifications;

	@Autowired
	PasswordEncoder passwordEncoder;

	@Autowired
	DataSource dataSource;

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
		PasswordEncoder real = this.passwordEncoder;
		usePasswordEncoder(new PasswordEncoder() {
			@Override
			public String encode(CharSequence rawPassword) {
				task.run();

				return real.encode(rawPassword);
			}

			@Override
			public boolean matches(CharSequence rawPassword, String encodedPassword) {
				task.run();

				return real.matches(rawPassword, encodedPassword);
			}
		});
	}

	/** 빈을 바꾸면(@MockitoSpyBean) 컨텍스트가 새로 떠서 느리므로, 서비스가 쓰는 것만 잠시 바꾼다 */
	private void usePasswordEncoder(PasswordEncoder encoder) {
		ReflectionTestUtils.setField(AopTestUtils.<SignupService>getTargetObject(this.signupService), "passwordEncoder",
				encoder);
	}

}
