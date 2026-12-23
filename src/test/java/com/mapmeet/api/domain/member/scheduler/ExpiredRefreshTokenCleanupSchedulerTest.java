package com.mapmeet.api.domain.member.scheduler;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.domain.member.domain.RefreshToken;
import com.mapmeet.api.domain.member.repository.RefreshTokenRepository;
import com.mapmeet.api.support.IntegrationTestSupport;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/** 만료 경계값은 RefreshTokenRepositoryTest가 검사한다. 여기서는 작업이 실제로 지우는지(배선)만 본다 */
class ExpiredRefreshTokenCleanupSchedulerTest extends IntegrationTestSupport {

	@Autowired
	ExpiredRefreshTokenCleanupScheduler scheduler;

	@Autowired
	RefreshTokenRepository refreshTokenRepository;

	@Autowired
	JdbcTemplate jdbcTemplate;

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

	@Test
	void 다른_서버가_잠금을_쥐고_있으면_정리_작업을_건너뛴다() {
		RefreshToken expired = token(this.fixtures.member(), "a", this.clock.now().minusDays(1));
		lockedByOtherServer("deleteExpiredRefreshTokens");

		this.scheduler.deleteExpiredRefreshTokens();

		assertThat(this.refreshTokenRepository.findAll()).extracting(RefreshToken::getId)
			.containsExactly(expired.getId());
	}

	/** 잠금 시각은 TestClock이 아니라 DB의 UTC 시각이다 (V15) */
	private void lockedByOtherServer(String jobName) {
		this.jdbcTemplate.update(
				"INSERT INTO shedlock (name, lock_until, locked_at, locked_by)"
						+ " VALUES (?, UTC_TIMESTAMP(3) + INTERVAL 5 MINUTE, UTC_TIMESTAMP(3), 'other-server')"
						+ " ON DUPLICATE KEY UPDATE lock_until = VALUES(lock_until), locked_by = VALUES(locked_by)",
				jobName);
	}

	private RefreshToken token(Member member, String hashDigit, LocalDateTime expiresAt) {
		return this.refreshTokenRepository
			.save(new RefreshToken(member, hashDigit.repeat(64), "f".repeat(36), expiresAt));
	}

}
