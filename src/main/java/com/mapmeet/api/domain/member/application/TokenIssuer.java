package com.mapmeet.api.domain.member.application;

import java.time.Clock;
import java.time.LocalDateTime;

import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.domain.member.domain.RefreshToken;
import com.mapmeet.api.domain.member.repository.RefreshTokenRepository;
import com.mapmeet.api.global.security.JwtProperties;
import com.mapmeet.api.global.security.JwtTokenProvider;
import com.mapmeet.api.global.security.RefreshTokenGenerator;
import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Component;

/**
 * 액세스 토큰과 리프레시 토큰을 함께 발급한다. 리프레시 토큰은 해시만 저장하고, 만료는 발급 시각부터 refresh-token-ttl(14일)이다 (재발급할
 * 때마다 다시 잡는 연장형). 호출하는 서비스의 트랜잭션 안에서 쓴다.
 */
@Component
@RequiredArgsConstructor
public class TokenIssuer {

	private final Clock clock;

	private final JwtProperties jwtProperties;

	private final JwtTokenProvider jwtTokenProvider;

	private final RefreshTokenGenerator refreshTokenGenerator;

	private final RefreshTokenRepository refreshTokenRepository;

	public IssuedTokens issue(Member member, String familyId) {
		String refreshToken = this.refreshTokenGenerator.generate();
		LocalDateTime expiresAt = LocalDateTime.now(this.clock).plus(this.jwtProperties.refreshTokenTtl());
		RefreshToken stored = new RefreshToken(member, this.refreshTokenGenerator.hash(refreshToken), familyId,
				expiresAt);

		this.refreshTokenRepository.save(stored);

		String accessToken = this.jwtTokenProvider.createAccessToken(member.getId(), member.getRole().name());

		return new IssuedTokens(accessToken, refreshToken);
	}

}
