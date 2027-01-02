package com.mapmeet.api.domain.sanction.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.domain.sanction.domain.Sanction;
import com.mapmeet.api.domain.sanction.domain.SanctionType;
import com.mapmeet.api.support.RepositoryTestSupport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import org.springframework.beans.factory.annotation.Autowired;

/** 제재 이력: 7일·30일 참가 제한을 받은 적이 있는지. 받은 시점은 따지지 않는다 */
class RestrictionHistoryQueryTest extends RepositoryTestSupport {

	@Autowired
	SanctionRepository sanctionRepository;

	@ParameterizedTest
	@CsvSource({ "RESTRICT_7D, true", "RESTRICT_30D, true", "WARNING, false", "CREATE_RESTRICT_7D, false",
			"BAN, false" })
	void 참가_제한만_제재_이력으로_센다(SanctionType type, boolean expected) {
		Member member = fixtures.member();
		sanction(member, type);

		assertThat(this.sanctionRepository.existsParticipationRestriction(member.getId())).isEqualTo(expected);
	}

	@Test
	void 이의_제기로_취소된_제한과_다른_회원의_제한은_세지_않는다() {
		Member member = fixtures.member();
		Sanction revoked = sanction(member, SanctionType.RESTRICT_7D);
		em.createNativeQuery("update sanction set revoked_at = starts_at where id = :id")
			.setParameter("id", revoked.getId())
			.executeUpdate();
		sanction(fixtures.member(), SanctionType.RESTRICT_7D);

		assertThat(this.sanctionRepository.existsParticipationRestriction(member.getId())).isFalse();
	}

	/** 경고·영구 정지는 종료 시각이 없다 (ck_sanction_period) */
	private Sanction sanction(Member member, SanctionType type) {
		boolean endless = type == SanctionType.WARNING || type == SanctionType.BAN;
		Sanction sanction = Sanction.builder()
			.member(member)
			.type(type)
			.startsAt(clock.now().minusYears(2))
			.endsAt(endless ? null : clock.now().minusYears(2).plusDays(7))
			.build();

		return this.sanctionRepository.saveAndFlush(sanction);
	}

}
