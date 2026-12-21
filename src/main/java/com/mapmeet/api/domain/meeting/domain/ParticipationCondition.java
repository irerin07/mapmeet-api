package com.mapmeet.api.domain.meeting.domain;

import java.time.LocalDate;
import java.time.Period;
import java.util.Set;

import com.mapmeet.api.domain.member.domain.Gender;

/** 모임의 참가 조건. 연령대가 비어 있으면 연령 무관 */
public record ParticipationCondition(GenderCondition genderCondition, Set<AgeBand> ageBands) {

	/** 나이는 {@code onDate} 기준 만 나이. 모임 개설·참가 신청은 모임 날짜를 넘긴다 */
	public boolean allows(Gender gender, LocalDate birthDate, LocalDate onDate) {
		return allowsGender(gender) && allowsAge(Period.between(birthDate, onDate).getYears());
	}

	/** 만 나이로 연령대를 정한다. 연령대 조건이 비어 있으면 연령 무관 */
	private boolean allowsAge(int age) {
		if (this.ageBands == null || this.ageBands.isEmpty()) {
			return true;
		}

		return AgeBand.ofAge(age).filter(this.ageBands::contains).isPresent();
	}

	private boolean allowsGender(Gender gender) {
		return this.genderCondition == GenderCondition.ANY || this.genderCondition.name().equals(gender.name());
	}

}
