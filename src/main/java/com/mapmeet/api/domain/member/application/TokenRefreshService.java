package com.mapmeet.api.domain.member.application;

import java.time.Clock;
import java.time.LocalDateTime;

import com.mapmeet.api.domain.member.domain.RefreshToken;
import com.mapmeet.api.domain.member.repository.RefreshTokenRepository;
import com.mapmeet.api.global.error.ApiException;
import com.mapmeet.api.global.error.ErrorCode;
import com.mapmeet.api.global.security.RefreshTokenGenerator;
import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 리프레시 토큰 재발급(회전). 받은 토큰은 사용됨으로 표시하고, 같은 로그인 묶음에 새 토큰을 발급한다.
 */
@Service
@RequiredArgsConstructor
public class TokenRefreshService {

	private final Clock clock;

	private final RefreshTokenGenerator refreshTokenGenerator;

	private final RefreshTokenRepository refreshTokenRepository;

	private final TokenIssuer tokenIssuer;

	@Transactional
	public IssuedTokens refresh(String refreshToken) {
		LocalDateTime now = LocalDateTime.now(this.clock);
		RefreshToken stored = this.refreshTokenRepository.findByTokenHash(this.refreshTokenGenerator.hash(refreshToken))
			.filter((token) -> !token.isExpiredAt(now))
			.orElseThrow(() -> new ApiException(ErrorCode.INVALID_REFRESH_TOKEN));

		stored.markUsed(now);

		return this.tokenIssuer.issue(stored.getMember(), stored.getFamilyId());
	}

}
