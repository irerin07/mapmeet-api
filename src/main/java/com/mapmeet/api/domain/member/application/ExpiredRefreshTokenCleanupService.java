package com.mapmeet.api.domain.member.application;

import java.time.Clock;
import java.time.LocalDateTime;

import com.mapmeet.api.domain.member.repository.RefreshTokenRepository;
import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 만료된 리프레시 토큰을 지운다. 여러 번 돌거나 두 서버에서 함께 돌아도 결과가 같다 */
@Service
@RequiredArgsConstructor
public class ExpiredRefreshTokenCleanupService {

	private final Clock clock;

	private final RefreshTokenRepository refreshTokenRepository;

	/** 지운 토큰 수를 돌려준다 */
	@Transactional
	public int deleteExpired() {
		return this.refreshTokenRepository.deleteExpired(LocalDateTime.now(this.clock));
	}

}
