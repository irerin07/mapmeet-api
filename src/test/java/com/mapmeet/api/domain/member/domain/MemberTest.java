package com.mapmeet.api.domain.member.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.LocalDateTime;

import com.mapmeet.api.global.common.Gender;
import org.junit.jupiter.api.Test;

/**
 * 모임 개설 제한(7일 제한, 24시간 개설 금지)은 종료 시각을 create_restricted_until 하나에 쓴다. 탈퇴 프로시저가 이 칸을 보고
 * 재가입을 막는다.
 */
class MemberTest {

	private static final LocalDateTime NOW = LocalDateTime.of(2027, 1, 4, 10, 0);

	@Test
	void 개설_제한이_없으면_주어진_종료_시각으로_개설_제한을_건다() {
		Member member = member();

		member.restrictCreateUntil(NOW.plusHours(24));

		assertThat(member.getCreateRestrictedUntil()).isEqualTo(NOW.plusHours(24));
	}

	@Test
	void 더_늦은_개설_제한이_이미_있으면_그대로_둔다() {
		Member member = member();
		member.restrictCreateUntil(NOW.plusDays(7));

		member.restrictCreateUntil(NOW.plusHours(24));

		assertThat(member.getCreateRestrictedUntil()).isEqualTo(NOW.plusDays(7));
	}

	private Member member() {
		return Member.builder()
			.email("member@test.dev")
			.passwordHash("{noop}x")
			.realName("홍길동")
			.gender(Gender.MALE)
			.birthDate(LocalDate.of(1995, 1, 1))
			.ciHash("1".repeat(64))
			.nickname("회원")
			.build();
	}

}
