package com.mapmeet.api.domain.member.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.LocalDateTime;

import com.mapmeet.api.global.common.Gender;
import org.junit.jupiter.api.Test;

/** 분쟁 대응을 위해 탈퇴 뒤 1년 동안 따로 보관하는 개인정보 */
class WithdrawnMemberArchiveTest {

	private static final LocalDateTime NOW = LocalDateTime.of(2027, 1, 4, 10, 0);

	@Test
	void 탈퇴_전의_개인정보를_담고_1년_뒤에_파기한다() {
		Member member = MemberWithdrawTest.member();

		WithdrawnMemberArchive archive = WithdrawnMemberArchive.of(member, NOW);
		member.withdraw(NOW);

		assertThat(archive)
			.extracting("email", "realName", "gender", "birthDate", "nickname", "profileImageUrl", "withdrawnAt",
					"purgeAt")
			.containsExactly("withdraw@test.dev", "홍길동", Gender.MALE, LocalDate.of(1995, 1, 1), "탈퇴예정",
					"https://img.test/p.jpg", NOW, LocalDateTime.of(2028, 1, 4, 10, 0));
	}

}
