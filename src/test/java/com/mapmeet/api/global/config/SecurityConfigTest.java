package com.mapmeet.api.global.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * 통합 테스트는 빠른 비밀번호 인코더로 바꿔 쓰므로(TestPasswordEncoderConfiguration), 운영에서 쓰는 인코더는 여기서 직접
 * 확인한다.
 */
class SecurityConfigTest {

	@Test
	void 운영_비밀번호는_강도_10의_bcrypt로_저장하고_검증한다() {
		PasswordEncoder encoder = new SecurityConfig().passwordEncoder();

		String hash = encoder.encode("password1!");

		assertThat(hash).startsWith("{bcrypt}$2a$10$");
		assertThat(encoder.matches("password1!", hash)).isTrue();
		assertThat(encoder.matches("password2!", hash)).isFalse();
	}

}
