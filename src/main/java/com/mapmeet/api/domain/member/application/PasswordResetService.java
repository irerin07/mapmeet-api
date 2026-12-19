package com.mapmeet.api.domain.member.application;

import java.time.Clock;
import java.time.LocalDateTime;

import com.mapmeet.api.domain.identity.application.CiHasher;
import com.mapmeet.api.domain.identity.application.IdentityVerificationClient;
import com.mapmeet.api.domain.identity.application.VerifiedIdentity;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.domain.member.domain.MemberStatus;
import com.mapmeet.api.domain.member.repository.MemberRepository;
import com.mapmeet.api.domain.member.repository.RefreshTokenRepository;
import com.mapmeet.api.global.error.ApiException;
import com.mapmeet.api.global.error.ErrorCode;
import lombok.RequiredArgsConstructor;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 비밀번호 재설정. 본인인증 결과의 CI 해시로 회원을 찾는다 (CI 해시는 회원마다 하나뿐이다). 새 비밀번호를 설정하면 그 회원의 리프레시 토큰을 모두
 * 지워 모든 기기에서 로그아웃시킨다. 이미 발급된 액세스 토큰은 만료(30분)까지 유효하다. 영구 정지 회원은 본인임이 확인됐으므로 정지 사실을 알려 주고
 * 비밀번호는 바꾸지 않는다.
 */
@Service
@RequiredArgsConstructor
public class PasswordResetService {

	private final Clock clock;

	private final IdentityVerificationClient identityVerificationClient;

	private final CiHasher ciHasher;

	private final PasswordEncoder passwordEncoder;

	private final MemberRepository memberRepository;

	private final RefreshTokenRepository refreshTokenRepository;

	@Transactional
	public void reset(String identityVerificationId, String newPassword) {
		VerifiedIdentity identity = this.identityVerificationClient.find(identityVerificationId)
			.orElseThrow(() -> new ApiException(ErrorCode.IDENTITY_VERIFICATION_NOT_FOUND));
		if (identity.isExpiredAt(LocalDateTime.now(this.clock))) {
			throw new ApiException(ErrorCode.IDENTITY_VERIFICATION_EXPIRED);
		}

		Member member = this.memberRepository.findByCiHash(this.ciHasher.hash(identity.ci()))
			.orElseThrow(() -> new ApiException(ErrorCode.MEMBER_NOT_FOUND));
		if (member.getStatus() == MemberStatus.BANNED) {
			throw new ApiException(ErrorCode.BANNED_MEMBER);
		}

		if (newPassword.equalsIgnoreCase(member.getEmail())) {
			throw new ApiException(ErrorCode.PASSWORD_SAME_AS_EMAIL);
		}

		if (this.passwordEncoder.matches(newPassword, member.getPasswordHash())) {
			throw new ApiException(ErrorCode.PASSWORD_SAME_AS_CURRENT);
		}

		member.changePassword(this.passwordEncoder.encode(newPassword));
		this.refreshTokenRepository.deleteByMemberId(member.getId());
	}

}
