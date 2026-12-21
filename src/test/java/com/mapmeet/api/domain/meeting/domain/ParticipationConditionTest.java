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
	void 연령대_조건이_없으면_나이와_관계없이_맞는다() {
		ParticipationCondition condition = new ParticipationCondition(GenderCondition.ANY, Set.of());

		assertThat(condition.allows(Gender.MALE, LocalDate.of(1950, 1, 1), TODAY)).isTrue();
	}

	@Test
	void 만_30세_생일_전날은_20대라_30대_조건에_맞지_않는다() {
		ParticipationCondition condition = new ParticipationCondition(GenderCondition.ANY, Set.of(AgeBand.THIRTIES));

		assertThat(condition.allows(Gender.MALE, LocalDate.of(1996, 12, 21), TODAY)).isFalse();
	}

	@Test
	void 만_30세_생일_당일부터_30대_조건에_맞는다() {
		ParticipationCondition condition = new ParticipationCondition(GenderCondition.ANY, Set.of(AgeBand.THIRTIES));

		assertThat(condition.allows(Gender.MALE, LocalDate.of(1996, 12, 20), TODAY)).isTrue();
	}

	@Test
	void 여러_연령대_중_하나에_들면_맞는다() {
		ParticipationCondition condition = new ParticipationCondition(GenderCondition.ANY,
				Set.of(AgeBand.TWENTIES, AgeBand.FIFTY_PLUS));

		assertThat(condition.allows(Gender.MALE, LocalDate.of(1950, 1, 1), TODAY)).isTrue();
	}

	@Test
	void 성별은_맞아도_연령대가_빠져_있으면_맞지_않는다() {
		ParticipationCondition condition = new ParticipationCondition(GenderCondition.MALE, Set.of(AgeBand.FORTIES));

		assertThat(condition.allows(Gender.MALE, BORN_1995, TODAY)).isFalse();
	}

	@Test
	void 성별_조건과_다른_성별이면_맞지_않는다() {
		ParticipationCondition condition = new ParticipationCondition(GenderCondition.FEMALE, Set.of());

		assertThat(condition.allows(Gender.MALE, BORN_1995, TODAY)).isFalse();
	}

}
