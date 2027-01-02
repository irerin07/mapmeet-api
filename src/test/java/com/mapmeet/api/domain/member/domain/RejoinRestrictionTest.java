package com.mapmeet.api.domain.member.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import org.springframework.test.util.ReflectionTestUtils;

/** 탈퇴할 때 같은 사람의 재가입을 언제까지 막을지 정하는 규칙 */
class RejoinRestrictionTest {

	private static final LocalDateTime NOW = LocalDateTime.of(2027, 1, 4, 10, 0);

	/** 사유가 겹치면 영구 정지, 참가 제한 이력, 진행 중인 개설 제한 순으로 하나만 남긴다 */
	@ParameterizedTest
	@CsvSource({ "BANNED, false, , BANNED, 2032-01-04T10:00",
			"BANNED, true, 2027-01-07T10:00, BANNED, 2032-01-04T10:00", "ACTIVE, true, , SANCTIONED, 2028-01-04T10:00",
			"ACTIVE, true, 2027-01-07T10:00, SANCTIONED, 2028-01-04T10:00",
			"ACTIVE, false, 2027-01-04T10:01, CREATE_RESTRICTED, 2027-01-04T10:01" })
	void 탈퇴하면_사유에_맞는_기간_동안_재가입을_막는다(MemberStatus status, boolean sanctioned, LocalDateTime createRestrictedUntil,
			RejoinRestrictionReason reason, LocalDateTime expiresAt) {
		Member member = member(status, createRestrictedUntil);

		Optional<RejoinRestriction> restriction = RejoinRestriction.onWithdrawal(member, sanctioned, NOW);

		assertThat(restriction).hasValueSatisfying((found) -> {
			assertThat(found.getCiHash()).isEqualTo(member.getCiHash());
			assertThat(found.getReason()).isEqualTo(reason);
			assertThat(found.getExpiresAt()).isEqualTo(expiresAt);
		});
	}

	@Test
	void 제한_이력이_없으면_재가입을_막지_않는다() {
		assertThat(RejoinRestriction.onWithdrawal(member(MemberStatus.ACTIVE, null), false, NOW)).isEmpty();
	}

	@Test
	void 개설_제한이_탈퇴_시각에_정확히_끝났으면_재가입을_막지_않는다() {
		assertThat(RejoinRestriction.onWithdrawal(member(MemberStatus.ACTIVE, NOW), false, NOW)).isEmpty();
	}

	private static Member member(MemberStatus status, LocalDateTime createRestrictedUntil) {
		Member member = MemberWithdrawTest.member();
		ReflectionTestUtils.setField(member, "status", status);
		ReflectionTestUtils.setField(member, "createRestrictedUntil", createRestrictedUntil);

		return member;
	}

}
