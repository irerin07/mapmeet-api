package com.mapmeet.api.domain.meeting.api;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

/** 시각의 날짜가 {@link SupportedDates} 범위 안인지 검사한다. null은 통과시킨다 (필수 여부는 @NotNull이 맡는다) */
@Documented
@Constraint(validatedBy = OnSupportedDateValidator.class)
@Target({ ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT })
@Retention(RetentionPolicy.RUNTIME)
public @interface OnSupportedDate {

	String message() default "날짜를 확인해 주세요.";

	Class<?>[] groups() default {};

	Class<? extends Payload>[] payload() default {};

}
