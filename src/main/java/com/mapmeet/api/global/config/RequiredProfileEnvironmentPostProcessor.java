package com.mapmeet.api.global.config;

import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.ConfigurableEnvironment;

/**
 * 활성 프로필 없이 띄우면 시작을 막는다. 프로필을 빠뜨리면 local 전용 가짜 본인인증이나 로컬용 비밀키로 뜰 수 있기 때문이다. 설정 파일을 읽은 직후,
 * 빈(DB 연결, Flyway)을 만들기 전에 돈다. META-INF/spring.factories에 등록한다.
 */
public class RequiredProfileEnvironmentPostProcessor implements EnvironmentPostProcessor {

	@Override
	public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
		if (environment.getActiveProfiles().length == 0) {
			throw new IllegalStateException(
					"활성 프로필이 없습니다. spring.profiles.active(환경 변수 SPRING_PROFILES_ACTIVE)로 프로필을 지정하세요");
		}
	}

}
