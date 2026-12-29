package com.mapmeet.api.domain.member.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.LocalDateTime;

import com.mapmeet.api.global.common.Gender;
import org.junit.jupiter.api.Test;

import org.springframework.test.util.ReflectionTestUtils;

/**
 * 모임 개설을 막는 제한. 7일·30일 참가 제한 기간에는 참가와 개설을 모두 막고, 개설 제한(7일 제한, 24시간 개설 금지)은 개설만 막는다. 제한은
 * 종료 시각이 되면 풀린다.
 */
class MemberMeetingCreateTest {

	private static final LocalDateTime NOW = LocalDateTime.of(2027, 1, 4, 10, 0);

	@Test
	void 제한이_없으면_참가_제한도_개설_제한도_아니다() {
		Member member = member();

		assertThat(member.isRestrictedAt(NOW)).isFalse();
		assertThat(member.isCreateRestrictedAt(NOW)).isFalse();
	}

	@Test
	void 참가_제한_종료_1분_전에는_참가_제한_중이다() {
		Member member = member();
		member.restrictUntil(NOW.plusMinutes(1));

		assertThat(member.isRestrictedAt(NOW)).isTrue();
	}

	@Test
	void 참가_제한_종료_시각이_되면_제한이_풀린다() {
		Member member = member();
		member.restrictUntil(NOW);

		assertThat(member.isRestrictedAt(NOW)).isFalse();
	}

	@Test
	void 개설_제한_종료_1분_전에는_개설_제한_중이다() {
		Member member = member();
		ReflectionTestUtils.setField(member, "createRestrictedUntil", NOW.plusMinutes(1));

		assertThat(member.isCreateRestrictedAt(NOW)).isTrue();
	}

	@Test
	void 개설_제한_종료_시각이_되면_개설_제한이_풀린다() {
		Member member = member();
		ReflectionTestUtils.setField(member, "createRestrictedUntil", NOW);

		assertThat(member.isCreateRestrictedAt(NOW)).isFalse();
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
