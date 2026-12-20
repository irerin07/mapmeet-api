package com.mapmeet.api.domain.meeting.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.Set;

import com.mapmeet.api.domain.member.domain.Gender;
import org.junit.jupiter.api.Test;

/** 모임의 참가 조건(성별, 연령대). 방장도 자기 모임의 조건에 맞아야 개설할 수 있다 */
class ParticipationConditionTest {

	private static final LocalDate TODAY = LocalDate.of(2026, 12, 20);

	private static final LocalDate BORN_1995 = LocalDate.of(1995, 3, 15);

	@Test
	void 성별_조건이_없으면_누구나_맞는다() {
		ParticipationCondition condition = new ParticipationCondition(GenderCondition.ANY, Set.of());

		assertThat(condition.allows(Gender.MALE, BORN_1995, TODAY)).isTrue();
		assertThat(condition.allows(Gender.FEMALE, BORN_1995, TODAY)).isTrue();
	}

	@Test
	void 성별_조건과_같은_성별이면_맞는다() {
		ParticipationCondition condition = new ParticipationCondition(GenderCondition.FEMALE, Set.of());

		assertThat(condition.allows(Gender.FEMALE, BORN_1995, TODAY)).isTrue();
	}

	@Test
	void 성별_조건과_다른_성별이면_맞지_않는다() {
		ParticipationCondition condition = new ParticipationCondition(GenderCondition.FEMALE, Set.of());

		assertThat(condition.allows(Gender.MALE, BORN_1995, TODAY)).isFalse();
	}

}
