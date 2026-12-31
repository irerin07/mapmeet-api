package com.mapmeet.api.domain.meeting.api;

import java.time.LocalDateTime;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

/** {@link OnSupportedDate} 검사기 */
public class OnSupportedDateValidator implements ConstraintValidator<OnSupportedDate, LocalDateTime> {

	@Override
	public boolean isValid(LocalDateTime time, ConstraintValidatorContext context) {
		return time == null || SupportedDates.contains(time.toLocalDate());
	}

}
