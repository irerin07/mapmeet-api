package com.mapmeet.api.domain.member.application;

import java.util.Optional;
import java.util.UUID;

import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.domain.member.domain.MemberStatus;
import com.mapmeet.api.domain.member.repository.MemberRepository;
import com.mapmeet.api.global.error.ApiException;
import com.mapmeet.api.global.error.ErrorCode;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 이메일·비밀번호 로그인. 로그인할 때마다 새 로그인 묶음(familyId)을 시작한다. 영구 정지 회원은 비밀번호가 맞을 때만 정지 사실을 알려 준다
 * (비밀번호를 모르는 사람에게 계정 상태를 드러내지 않는다). 기간 제한 회원은 로그인되고 참가·개설만 막힌다.
 */
@Service
public class LoginService {

	private final PasswordEncoder passwordEncoder;

	private final MemberRepository memberRepository;

	private final TokenIssuer tokenIssuer;

	/** 없는 이메일일 때 비교할 해시. 응답 시간으로 가입 여부를 알아내지 못하게 실제 회원과 같은 비용을 들인다 */
	private final String dummyPasswordHash;

	public LoginService(PasswordEncoder passwordEncoder, MemberRepository memberRepository, TokenIssuer tokenIssuer) {
		this.passwordEncoder = passwordEncoder;
		this.memberRepository = memberRepository;
		this.tokenIssuer = tokenIssuer;
		this.dummyPasswordHash = passwordEncoder.encode(UUID.randomUUID().toString());
	}

	@Transactional
	public IssuedTokens login(String email, String password) {
		Optional<Member> found = this.memberRepository.findByEmail(email);
		String passwordHash = found.map(Member::getPasswordHash).orElse(this.dummyPasswordHash);
		boolean matches = this.passwordEncoder.matches(password, passwordHash);
		if (found.isEmpty() || !matches) {
			throw new ApiException(ErrorCode.INVALID_CREDENTIALS);
		}

		Member member = found.get();
		if (member.getStatus() == MemberStatus.BANNED) {
			throw new ApiException(ErrorCode.BANNED_MEMBER);
		}

		return this.tokenIssuer.issue(member, UUID.randomUUID().toString());
	}

}
