package com.mapmeet.api.global.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.context.ConfigurableApplicationContext;

/**
 * 프로필을 빠뜨리고 띄우면 가짜 본인인증(local 전용)이나 로컬용 비밀키로 뜰 위험이 있어, 활성 프로필이 없으면 시작을 막는다. 빈 설정 클래스로 실제
 * SpringApplication을 띄워 spring.factories 등록과 실행 순서까지 확인한다 (DB는 쓰지 않는다).
 */
class RequiredProfileEnvironmentPostProcessorTest {

	@Test
	void 활성_프로필_없이_실행하면_앱이_시작되지_않는다() {
		SpringApplication application = new SpringApplication(EmptyTestConfiguration.class);
		application.setWebApplicationType(WebApplicationType.NONE);

		assertThatThrownBy(application::run).isInstanceOf(IllegalStateException.class)
			.hasMessageContaining("spring.profiles.active");
	}

	@Test
	void 활성_프로필을_주면_앱이_시작된다() {
		SpringApplication application = new SpringApplication(EmptyTestConfiguration.class);
		application.setWebApplicationType(WebApplicationType.NONE);

		try (ConfigurableApplicationContext context = application.run("--spring.profiles.active=local")) {
			assertThat(context.getEnvironment().getActiveProfiles()).containsExactly("local");
		}
	}

}
