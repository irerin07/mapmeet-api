package com.mapmeet.api.domain.meeting.api;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

/** {@link TenMinuteStep} 검사기 */
public class TenMinuteStepValidator implements ConstraintValidator<TenMinuteStep, Integer> {

	@Override
	public boolean isValid(Integer minutes, ConstraintValidatorContext context) {
		return minutes == null || minutes % 10 == 0;
	}

}
