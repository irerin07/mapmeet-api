package com.mapmeet.api.domain.meeting.domain;

import java.time.LocalDate;
import java.util.Set;

import com.mapmeet.api.domain.member.domain.Gender;

/** 모임의 참가 조건. 연령대가 비어 있으면 연령 무관 */
public record ParticipationCondition(GenderCondition genderCondition, Set<AgeBand> ageBands) {

	public boolean allows(Gender gender, LocalDate birthDate, LocalDate today) {
		return allowsGender(gender);
	}

	private boolean allowsGender(Gender gender) {
		return this.genderCondition == GenderCondition.ANY || this.genderCondition.name().equals(gender.name());
	}

}
