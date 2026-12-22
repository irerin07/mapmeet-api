package com.mapmeet.api.domain.member.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import org.springframework.test.util.ReflectionTestUtils;

/** 회원 상태 판단. 영구 정지·탈퇴로 바꾸는 메서드가 아직 없어 상태 값은 직접 넣는다 */
class MemberStatusTest {

	@ParameterizedTest
	@CsvSource({ "ACTIVE, false, false", "BANNED, true, false", "WITHDRAWN, false, true" })
	void 영구_정지와_탈퇴는_서로_다른_상태다(MemberStatus status, boolean banned, boolean withdrawn) {
		Member member = Member.builder().build();
		ReflectionTestUtils.setField(member, "status", status);

		assertThat(member.isBanned()).isEqualTo(banned);
		assertThat(member.isWithdrawn()).isEqualTo(withdrawn);
	}

}
