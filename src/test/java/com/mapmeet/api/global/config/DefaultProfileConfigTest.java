package com.mapmeet.api.global.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.List;

import org.junit.jupiter.api.Test;

import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.ClassPathResource;

/**
 * 기본 프로필을 두면 프로필을 빠뜨렸을 때 그 프로필(예: local)로 뜬다. 프로필은 실행할 때 항상 직접 지정한다.
 */
class DefaultProfileConfigTest {

	@Test
	void application_yml에_기본_프로필이_없다() throws IOException {
		List<PropertySource<?>> sources = new YamlPropertySourceLoader().load("application",
				new ClassPathResource("application.yml"));

		assertThat(sources).isNotEmpty()
			.allSatisfy((source) -> assertThat(source.getProperty("spring.profiles.default")).isNull());
	}

}
