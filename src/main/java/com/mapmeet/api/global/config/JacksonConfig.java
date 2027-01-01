package com.mapmeet.api.global.config;

import java.time.LocalDate;
import java.time.LocalDateTime;

import tools.jackson.databind.cfg.CoercionAction;
import tools.jackson.databind.cfg.CoercionInputShape;
import tools.jackson.databind.module.SimpleModule;
import tools.jackson.databind.type.LogicalType;

import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** application.yml의 spring.jackson만으로 막지 못하는, 형식이 틀린 값을 거절한다 (StrictJsonTest) */
@Configuration(proxyBeanMethods = false)
public class JacksonConfig {

	/** 공백뿐인 문자열(" ")은 allow-coercion-of-scalars를 꺼도 숫자 자리에서 null로 읽힌다 */
	@Bean
	JsonMapperBuilderCustomizer rejectBlankStringAsNull() {
		return (builder) -> builder.withCoercionConfigDefaults(
				(coercions) -> coercions.setCoercion(CoercionInputShape.EmptyString, CoercionAction.Fail));
	}

	/** allow-coercion-of-scalars는 문자열 자리를 막지 않아, 123이 "123"으로 읽힌다 */
	@Bean
	JsonMapperBuilderCustomizer rejectNumberAndBooleanAsString() {
		return (builder) -> builder.withCoercionConfig(LogicalType.Textual,
				(coercions) -> coercions.setCoercion(CoercionInputShape.Integer, CoercionAction.Fail)
					.setCoercion(CoercionInputShape.Float, CoercionAction.Fail)
					.setCoercion(CoercionInputShape.Boolean, CoercionAction.Fail));
	}

	@Bean
	JsonMapperBuilderCustomizer readDatesFromIsoTextOnly() {
		return (builder) -> builder.addModule(new SimpleModule("iso-text-dates")
			.addDeserializer(LocalDate.class, new IsoTextDeserializer<>(LocalDate.class, LocalDate::parse))
			.addDeserializer(LocalDateTime.class,
					new IsoTextDeserializer<>(LocalDateTime.class, LocalDateTime::parse)));
	}

}
