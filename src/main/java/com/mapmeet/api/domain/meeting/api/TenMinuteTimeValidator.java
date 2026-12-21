package com.mapmeet.api.domain.meeting.api;

import java.time.LocalDateTime;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

/** {@link TenMinuteStep}의 시각용 검사기. 분이 10분 단위이고 초·나노초가 없어야 한다 */
public class TenMinuteTimeValidator implements ConstraintValidator<TenMinuteStep, LocalDateTime> {

	@Override
	public boolean isValid(LocalDateTime time, ConstraintValidatorContext context) {
		return time == null || (time.getMinute() % 10 == 0 && time.getSecond() == 0 && time.getNano() == 0);
	}

}
