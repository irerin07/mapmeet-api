package com.mapmeet.api.domain.meeting.api;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

/** {@link TenMinuteMultiple} 검사기. 분 값이 10으로 나누어떨어져야 한다 */
public class TenMinuteMultipleValidator implements ConstraintValidator<TenMinuteMultiple, Integer> {

	@Override
	public boolean isValid(Integer minutes, ConstraintValidatorContext context) {
		return minutes == null || minutes % 10 == 0;
	}

}
