package com.mapmeet.api.domain.member.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.LocalDateTime;

import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.domain.member.domain.RefreshToken;
import com.mapmeet.api.global.common.Gender;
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
		Member member = member("token", "9");
		RefreshToken token = em.merge(new RefreshToken(member, "d".repeat(64), "f".repeat(36), NOW.plusDays(14)));
		em.flush();

		assertThat(this.refreshTokenRepository.markUsedIfUnused(token.getId(), NOW)).isEqualTo(1);
		assertThat(this.refreshTokenRepository.markUsedIfUnused(token.getId(), NOW.plusSeconds(1))).isZero();
	}

	@Test
	void 회원의_리프레시_토큰을_모두_지우면_로그인_묶음과_상관없이_그_회원의_토큰만_지워진다() {
		Member member = member("owner", "1");
		Member other = member("other", "2");
		em.merge(new RefreshToken(member, "a".repeat(64), "a".repeat(36), NOW.plusDays(14)));
		em.merge(new RefreshToken(member, "b".repeat(64), "b".repeat(36), NOW.plusDays(14)));
		RefreshToken othersToken = em.merge(new RefreshToken(other, "c".repeat(64), "c".repeat(36), NOW.plusDays(14)));
		em.flush();

		int deleted = this.refreshTokenRepository.deleteByMemberId(member.getId());

		assertThat(deleted).isEqualTo(2);
		assertThat(this.refreshTokenRepository.findAll()).extracting(RefreshToken::getId)
			.containsExactly(othersToken.getId());
	}

	@Test
	void 만료_시각이_됐거나_지난_토큰만_지우고_쓴_토큰이라도_만료_전이면_남긴다() {
		Member member = member("expired", "3");
		em.merge(new RefreshToken(member, "1".repeat(64), "a".repeat(36), NOW.minusSeconds(1)));
		em.merge(new RefreshToken(member, "2".repeat(64), "a".repeat(36), NOW));
		RefreshToken unused = em.merge(new RefreshToken(member, "3".repeat(64), "a".repeat(36), NOW.plusSeconds(1)));
		RefreshToken used = em.merge(new RefreshToken(member, "4".repeat(64), "a".repeat(36), NOW.plusSeconds(1)));
		em.flush();
		this.refreshTokenRepository.markUsedIfUnused(used.getId(), NOW.minusDays(1));

		int deleted = this.refreshTokenRepository.deleteExpired(NOW);

		assertThat(deleted).isEqualTo(2);
		assertThat(this.refreshTokenRepository.findAll()).extracting(RefreshToken::getId)
			.containsExactlyInAnyOrder(unused.getId(), used.getId());
	}

	private Member member(String name, String ciDigit) {
		return em.merge(Member.builder()
			.email(name + "@test.dev")
			.passwordHash("{noop}x")
			.realName("홍길동")
			.gender(Gender.MALE)
			.birthDate(LocalDate.of(1995, 1, 1))
			.ciHash(ciDigit.repeat(64))
			.nickname(name)
			.build());
	}

}
