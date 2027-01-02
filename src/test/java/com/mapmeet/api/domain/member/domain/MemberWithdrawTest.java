package com.mapmeet.api.domain.member.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.LocalDateTime;

import com.mapmeet.api.global.common.Gender;
import org.junit.jupiter.api.Test;

import org.springframework.test.util.ReflectionTestUtils;

/** 탈퇴하면 회원 행은 남기고 누구인지 알 수 있는 값을 모두 비운다 */
class MemberWithdrawTest {

	private static final LocalDateTime NOW = LocalDateTime.of(2027, 1, 4, 10, 0);

	@Test
	void 탈퇴하면_개인정보와_소개_비밀번호_CI가_비고_탈퇴_시각이_남는다() {
		Member member = member();

		member.withdraw(NOW);

		assertThat(member.isWithdrawn()).isTrue();
		assertThat(member.getWithdrawnAt()).isEqualTo(NOW);
		assertThat(member)
			.extracting("email", "passwordHash", "realName", "gender", "birthDate", "ciHash", "nickname",
					"profileImageUrl", "bio")
			.containsOnlyNulls();
	}

	static Member member() {
		Member member = Member.builder()
			.email("withdraw@test.dev")
			.passwordHash("{noop}x")
			.realName("홍길동")
			.gender(Gender.MALE)
			.birthDate(LocalDate.of(1995, 1, 1))
			.ciHash("7".repeat(64))
			.nickname("탈퇴예정")
			.build();
		ReflectionTestUtils.setField(member, "profileImageUrl", "https://img.test/p.jpg");
		ReflectionTestUtils.setField(member, "bio", "소개글");

		return member;
	}

}
