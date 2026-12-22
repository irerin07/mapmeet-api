package com.mapmeet.api.support;

import java.util.Map;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.DelegatingPasswordEncoder;
import org.springframework.security.crypto.password.NoOpPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * 통합 테스트는 비밀번호 해시를 가장 낮은 강도(4)의 bcrypt로 만들어 시간을 아낀다. 운영 설정은 SecurityConfigTest가 확인한다.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestPasswordEncoderConfiguration {

	private static final int LOWEST_STRENGTH = 4;

	/** noop은 TestFixtures가 만드는 회원의 비밀번호({noop} 접두어)를 검증하는 데 쓴다 */
	@Bean
	@Primary
	@SuppressWarnings("deprecation")
	PasswordEncoder testPasswordEncoder() {
		return new DelegatingPasswordEncoder("bcrypt", Map.of("bcrypt", new BCryptPasswordEncoder(LOWEST_STRENGTH),
				"noop", NoOpPasswordEncoder.getInstance()));
	}

}
