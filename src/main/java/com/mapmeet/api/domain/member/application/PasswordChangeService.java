package com.mapmeet.api.domain.member.application;

import com.mapmeet.api.domain.member.repository.MemberRepository;
import com.mapmeet.api.domain.member.repository.RefreshTokenRepository;
import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 새 비밀번호를 저장하고 모든 기기에서 로그아웃시킨다. 비밀번호 비교와 해시 계산은 {@code PasswordResetService}가 이 트랜잭션 밖에서
 * 먼저 끝낸다
 */
@Service
@RequiredArgsConstructor
public class PasswordChangeService {

	private final MemberRepository memberRepository;

	private final RefreshTokenRepository refreshTokenRepository;

	@Transactional
	public void change(long memberId, String newPasswordHash) {
		this.memberRepository.changePassword(memberId, newPasswordHash);
		this.refreshTokenRepository.deleteByMemberId(memberId);
	}

}
