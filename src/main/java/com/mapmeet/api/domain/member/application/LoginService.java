package com.mapmeet.api.domain.member.application;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.UUID;

import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.domain.member.domain.RefreshToken;
import com.mapmeet.api.domain.member.repository.MemberRepository;
import com.mapmeet.api.domain.member.repository.RefreshTokenRepository;
import com.mapmeet.api.global.error.ApiException;
import com.mapmeet.api.global.error.ErrorCode;
import com.mapmeet.api.global.security.JwtProperties;
import com.mapmeet.api.global.security.JwtTokenProvider;
import com.mapmeet.api.global.security.RefreshTokenGenerator;
import lombok.RequiredArgsConstructor;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 이메일·비밀번호 로그인. 로그인할 때마다 새 로그인 묶음(familyId)을 시작한다 */
@Service
@RequiredArgsConstructor
public class LoginService {

	private final Clock clock;

	private final JwtProperties jwtProperties;

	private final JwtTokenProvider jwtTokenProvider;

	private final RefreshTokenGenerator refreshTokenGenerator;

	private final PasswordEncoder passwordEncoder;

	private final MemberRepository memberRepository;

	private final RefreshTokenRepository refreshTokenRepository;

	@Transactional
	public IssuedTokens login(String email, String password) {
		Member member = this.memberRepository.findByEmail(email)
			.filter((found) -> this.passwordEncoder.matches(password, found.getPasswordHash()))
			.orElseThrow(() -> new ApiException(ErrorCode.INVALID_CREDENTIALS));

		String refreshToken = this.refreshTokenGenerator.generate();
		LocalDateTime expiresAt = LocalDateTime.now(this.clock).plus(this.jwtProperties.refreshTokenTtl());
		RefreshToken stored = new RefreshToken(member, this.refreshTokenGenerator.hash(refreshToken),
				UUID.randomUUID().toString(), expiresAt);

		this.refreshTokenRepository.save(stored);

		String accessToken = this.jwtTokenProvider.createAccessToken(member.getId(), member.getRole().name());

		return new IssuedTokens(accessToken, refreshToken);
	}

}
