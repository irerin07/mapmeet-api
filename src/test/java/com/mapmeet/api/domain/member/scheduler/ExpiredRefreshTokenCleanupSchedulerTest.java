package com.mapmeet.api.domain.member.scheduler;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.domain.member.domain.RefreshToken;
import com.mapmeet.api.domain.member.repository.RefreshTokenRepository;
import com.mapmeet.api.support.IntegrationTestSupport;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;

/** 만료 경계값은 RefreshTokenRepositoryTest가 검사한다. 여기서는 작업이 실제로 지우는지(배선)만 본다 */
class ExpiredRefreshTokenCleanupSchedulerTest extends IntegrationTestSupport {

	@Autowired
	ExpiredRefreshTokenCleanupScheduler scheduler;

	@Autowired
	RefreshTokenRepository refreshTokenRepository;

	@Test
	void 정리_작업을_실행하면_지금_시각_기준으로_만료된_토큰만_지워진다() {
		LocalDateTime now = this.clock.now();
		Member member = this.fixtures.member();
		token(member, "a", now.minusDays(1));
		RefreshToken valid = token(member, "b", now.plusDays(1));

		this.scheduler.deleteExpiredRefreshTokens();

		assertThat(this.refreshTokenRepository.findAll()).extracting(RefreshToken::getId)
			.containsExactly(valid.getId());
	}

	private RefreshToken token(Member member, String hashDigit, LocalDateTime expiresAt) {
		return this.refreshTokenRepository
			.save(new RefreshToken(member, hashDigit.repeat(64), "f".repeat(36), expiresAt));
	}

}
