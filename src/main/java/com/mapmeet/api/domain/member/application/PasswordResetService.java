package com.mapmeet.api.domain.member.application;

import com.mapmeet.api.domain.identity.application.CiHasher;
import com.mapmeet.api.domain.identity.application.IdentityVerificationClient;
import com.mapmeet.api.domain.identity.application.VerifiedIdentity;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.domain.member.repository.MemberRepository;
import lombok.RequiredArgsConstructor;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 비밀번호 재설정. 본인인증 결과의 CI 해시로 회원을 찾는다 (CI 해시는 회원마다 하나뿐이다) */
@Service
@RequiredArgsConstructor
public class PasswordResetService {

	private final IdentityVerificationClient identityVerificationClient;

	private final CiHasher ciHasher;

	private final PasswordEncoder passwordEncoder;

	private final MemberRepository memberRepository;

	@Transactional
	public void reset(String identityVerificationId, String newPassword) {
		VerifiedIdentity identity = this.identityVerificationClient.find(identityVerificationId).orElseThrow();
		Member member = this.memberRepository.findByCiHash(this.ciHasher.hash(identity.ci())).orElseThrow();

		member.changePassword(this.passwordEncoder.encode(newPassword));
	}

}
