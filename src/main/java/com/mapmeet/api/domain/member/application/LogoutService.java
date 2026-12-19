package com.mapmeet.api.domain.member.application;

import com.mapmeet.api.domain.member.repository.RefreshTokenRepository;
import com.mapmeet.api.global.security.RefreshTokenGenerator;
import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 로그아웃. 받은 리프레시 토큰이 속한 로그인 묶음만 지워 다른 기기 로그인은 남긴다. 없는 토큰이어도 조용히 끝낸다 (이미 로그아웃한 상태와 구분하지
 * 않는다). 이미 발급된 액세스 토큰은 만료(30분)까지 유효하다.
 */
@Service
@RequiredArgsConstructor
public class LogoutService {

	private final RefreshTokenGenerator refreshTokenGenerator;

	private final RefreshTokenRepository refreshTokenRepository;

	@Transactional
	public void logout(String refreshToken) {
		this.refreshTokenRepository.findByTokenHash(this.refreshTokenGenerator.hash(refreshToken))
			.ifPresent((stored) -> this.refreshTokenRepository.deleteByFamilyId(stored.getFamilyId()));
	}

}
