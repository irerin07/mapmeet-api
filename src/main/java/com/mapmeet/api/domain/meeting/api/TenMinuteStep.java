package com.mapmeet.api.domain.meeting.api;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

/** 분 값(정수)이나 시각(분이 10분 단위, 초 없음)이 10분 단위인지 검사한다. null은 통과시킨다 (필수 여부는 @NotNull이 맡는다) */
@Documented
@Constraint(validatedBy = { TenMinuteStepValidator.class, TenMinuteTimeValidator.class })
@Target({ ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT })
@Retention(RetentionPolicy.RUNTIME)
public @interface TenMinuteStep {

	String message() default "10분 단위로 입력해 주세요.";

	Class<?>[] groups() default {};

	Class<? extends Payload>[] payload() default {};

}
