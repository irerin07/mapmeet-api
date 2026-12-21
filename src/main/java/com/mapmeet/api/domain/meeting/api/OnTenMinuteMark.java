package com.mapmeet.api.domain.meeting.api;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

/** 시각이 10분 눈금 위에 있는지(분이 10의 배수, 초·나노초 0) 검사한다. null은 통과시킨다 (필수 여부는 @NotNull이 맡는다) */
@Documented
@Constraint(validatedBy = OnTenMinuteMarkValidator.class)
@Target({ ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT })
@Retention(RetentionPolicy.RUNTIME)
public @interface OnTenMinuteMark {

	String message() default "10분 단위로 입력해 주세요.";

	Class<?>[] groups() default {};

	Class<? extends Payload>[] payload() default {};

}
