package com.mapmeet.api.domain.member.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.support.RepositoryTestSupport;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;

/**
 * 모임 개설 제한(7일 제한, 24시간 개설 금지)은 종료 시각을 create_restricted_until 하나에 쓴다. 탈퇴할 때
 * RejoinRestriction이 이 칸을 보고 재가입을 막는다.
 */
class MemberCreateRestrictionTest extends RepositoryTestSupport {

	@Autowired
	MemberRepository memberRepository;

	@Test
	void 개설_제한이_없으면_주어진_종료_시각으로_개설_제한을_건다() {
		LocalDateTime now = clock.now();

		assertThat(restrictedUntilAfter(null, now.plusHours(24))).isEqualTo(now.plusHours(24));
	}

	@Test
	void 더_늦은_개설_제한이_이미_있으면_그대로_둔다() {
		LocalDateTime now = clock.now();

		assertThat(restrictedUntilAfter(now.plusDays(7), now.plusHours(24))).isEqualTo(now.plusDays(7));
	}

	@Test
	void 더_이른_개설_제한이_있으면_늦은_시각으로_늘린다() {
		LocalDateTime now = clock.now();

		assertThat(restrictedUntilAfter(now.plusHours(1), now.plusHours(24))).isEqualTo(now.plusHours(24));
	}

	private LocalDateTime restrictedUntilAfter(LocalDateTime current, LocalDateTime until) {
		Member member = fixtures.member();
		flushAndClear();
		em.createNativeQuery("update member set create_restricted_until = :until where id = :id")
			.setParameter("until", current)
			.setParameter("id", member.getId())
			.executeUpdate();

		this.memberRepository.restrictCreateUntil(member.getId(), until, clock.now());
		flushAndClear();

		return this.memberRepository.findById(member.getId()).orElseThrow().getCreateRestrictedUntil();
	}

}
