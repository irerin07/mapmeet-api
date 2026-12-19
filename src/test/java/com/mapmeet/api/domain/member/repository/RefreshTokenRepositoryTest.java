package com.mapmeet.api.domain.member.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.LocalDateTime;

import com.mapmeet.api.domain.member.domain.Gender;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.domain.member.domain.RefreshToken;
import com.mapmeet.api.support.RepositoryTestSupport;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;

/**
 * 재발급이 동시에 들어와도 한 토큰은 한 번만 쓰이도록, 사용 표시는 "아직 안 쓴 경우에만" 바꾸는 조건부 UPDATE로 한다.
 */
class RefreshTokenRepositoryTest extends RepositoryTestSupport {

	private static final LocalDateTime NOW = LocalDateTime.of(2027, 1, 4, 10, 0);

	@Autowired
	RefreshTokenRepository refreshTokenRepository;

	@Test
	void 사용_표시는_처음_한_번만_성공하고_두_번째는_0건이다() {
		Member member = em.merge(Member.builder()
			.email("token@test.dev")
			.passwordHash("{noop}x")
			.realName("홍길동")
			.gender(Gender.MALE)
			.birthDate(LocalDate.of(1995, 1, 1))
			.ciHash("9".repeat(64))
			.nickname("토큰")
			.build());
		RefreshToken token = em.merge(new RefreshToken(member, "d".repeat(64), "f".repeat(36), NOW.plusDays(14)));
		em.flush();

		assertThat(this.refreshTokenRepository.markUsedIfUnused(token.getId(), NOW)).isEqualTo(1);
		assertThat(this.refreshTokenRepository.markUsedIfUnused(token.getId(), NOW.plusSeconds(1))).isZero();
	}

}
