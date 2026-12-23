package com.mapmeet.api.domain.member.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.support.RepositoryTestSupport;
import org.junit.jupiter.api.Test;

/** 가입 입력 검사가 허용하는 가장 긴 값은 회원 테이블에도 들어가야 한다. 컬럼이 더 짧으면 가입이 500 오류가 된다 */
class MemberColumnLengthTest extends RepositoryTestSupport {

	private static final String LONGEST_EMAIL = "a".repeat(246) + "@test.dev";

	private static final String LONGEST_NICKNAME = "가나다라마바사아자차카타";

	@Test
	void 이메일_255자와_닉네임_12자는_회원_테이블에_저장된다() {
		Member saved = fixtures.member((builder) -> builder.email(LONGEST_EMAIL).nickname(LONGEST_NICKNAME));
		flushAndClear();

		Member found = em.find(Member.class, saved.getId());
		assertThat(found.getEmail()).hasSize(255).isEqualTo(LONGEST_EMAIL);
		assertThat(found.getNickname()).hasSize(12).isEqualTo(LONGEST_NICKNAME);
	}

}
