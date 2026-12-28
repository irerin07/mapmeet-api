package com.mapmeet.api.domain.member.application;

import java.util.Optional;
import java.util.UUID;

import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.domain.member.repository.MemberRepository;
import com.mapmeet.api.global.error.ApiException;
import com.mapmeet.api.global.error.ErrorCode;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * 이메일·비밀번호 로그인. 로그인할 때마다 새 로그인 묶음(familyId)을 시작한다. 영구 정지 회원은 비밀번호가 맞을 때만 정지 사실을 알려 준다
 * (비밀번호를 모르는 사람에게 계정 상태를 드러내지 않는다). 기간 제한 회원은 로그인되고 참가·개설만 막힌다.
 */
@Service
public class LoginService {

	private final PasswordEncoder passwordEncoder;

	private final MemberRepository memberRepository;

	private final LoginTokenService loginTokenService;

	/** 없는 이메일일 때 비교할 해시. 응답 시간으로 가입 여부를 알아내지 못하게 실제 회원과 같은 비용을 들인다 */
	private final String dummyPasswordHash;

	public LoginService(PasswordEncoder passwordEncoder, MemberRepository memberRepository,
			LoginTokenService loginTokenService) {
		this.passwordEncoder = passwordEncoder;
		this.memberRepository = memberRepository;
		this.loginTokenService = loginTokenService;
		this.dummyPasswordHash = passwordEncoder.encode(UUID.randomUUID().toString());
	}

	/** 여기에는 트랜잭션을 걸지 않는다. 느린 비밀번호 비교 동안 DB 연결을 쥐면 로그인이 몰릴 때 다른 요청이 연결을 얻지 못한다 */
	public IssuedTokens login(String email, String password) {
		Optional<Member> found = this.memberRepository.findByEmail(email);
		String passwordHash = found.map(Member::getPasswordHash).orElse(this.dummyPasswordHash);
		boolean matches = this.passwordEncoder.matches(password, passwordHash);
		if (found.isEmpty() || !matches) {
			throw new ApiException(ErrorCode.INVALID_CREDENTIALS);
		}

		return this.loginTokenService.issue(found.get().getId(), passwordHash);
	}

}
