package com.mapmeet.api.global.config;

import tools.jackson.databind.cfg.CoercionAction;
import tools.jackson.databind.cfg.CoercionInputShape;

import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** application.yml의 spring.jackson만으로 막지 못하는, 형식이 틀린 값을 거절한다 */
@Configuration(proxyBeanMethods = false)
public class JacksonConfig {

	/** 공백뿐인 문자열(" ")은 allow-coercion-of-scalars를 꺼도 숫자 자리에서 null로 읽힌다 (StrictJsonTest) */
	@Bean
	JsonMapperBuilderCustomizer rejectBlankStringAsNull() {
		return (builder) -> builder.withCoercionConfigDefaults(
				(coercions) -> coercions.setCoercion(CoercionInputShape.EmptyString, CoercionAction.Fail));
	}

}
