package com.mapmeet.api.domain.member.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.domain.member.domain.RejoinRestriction;
import com.mapmeet.api.domain.member.domain.RejoinRestrictionReason;
import com.mapmeet.api.support.RepositoryTestSupport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import org.springframework.beans.factory.annotation.Autowired;

/** 재가입 제한은 CI마다 한 행이다 (uk_rejoin_ci_hash) */
class RejoinRestrictionRepositoryTest extends RepositoryTestSupport {

	private static final LocalDateTime NOW = LocalDateTime.of(2027, 1, 4, 10, 0);

	@Autowired
	RejoinRestrictionRepository rejoinRestrictionRepository;

	@Test
	void 처음_제한하면_새로_남긴다() {
		Member member = fixtures.member();

		this.rejoinRestrictionRepository.saveOrExtend(sanctioned(member));

		assertThat(stored(member).getReason()).isEqualTo(RejoinRestrictionReason.SANCTIONED);
		assertThat(stored(member).getExpiresAt()).isEqualTo(NOW.plusYears(1));
	}

	/** 지난 제한이 끝나고 지워지기 전에 다시 가입했다가 또 탈퇴한 경우 */
	@ParameterizedTest
	@CsvSource({ "2027-01-04T09:00, 2028-01-04T10:00", "2031-01-01T00:00, 2031-01-01T00:00" })
	void 같은_CI의_제한이_남아_있으면_사유를_바꾸고_더_늦은_종료_시각을_남긴다(LocalDateTime before, LocalDateTime after) {
		Member member = fixtures.member();
		em.createNativeQuery("insert into rejoin_restriction (ci_hash, reason, expires_at) values (:ci, 'BANNED', :at)")
			.setParameter("ci", member.getCiHash())
			.setParameter("at", before)
			.executeUpdate();

		this.rejoinRestrictionRepository.saveOrExtend(sanctioned(member));

		assertThat(stored(member).getReason()).isEqualTo(RejoinRestrictionReason.SANCTIONED);
		assertThat(stored(member).getExpiresAt()).isEqualTo(after);
	}

	private static RejoinRestriction sanctioned(Member member) {
		return RejoinRestriction.onWithdrawal(member, true, NOW).orElseThrow();
	}

	private RejoinRestriction stored(Member member) {
		flushAndClear();

		return em.createQuery("select r from RejoinRestriction r where r.ciHash = :ci", RejoinRestriction.class)
			.setParameter("ci", member.getCiHash())
			.getSingleResult();
	}

}
