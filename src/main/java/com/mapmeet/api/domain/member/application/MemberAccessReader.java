package com.mapmeet.api.domain.member.application;

import com.mapmeet.api.domain.member.repository.MemberRepository;
import com.mapmeet.api.global.security.AccountAccess;
import com.mapmeet.api.global.security.AccountAccessReader;
import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Component;

/** 액세스 토큰은 만료까지 남으므로, 요청마다 회원의 지금 상태를 알려 준다 */
@Component
@RequiredArgsConstructor
class MemberAccessReader implements AccountAccessReader {

	private final MemberRepository memberRepository;

	@Override
	public AccountAccess accessOf(long memberId) {
		return this.memberRepository.findById(memberId)
			.filter((member) -> !member.isWithdrawn())
			.map((member) -> member.isBanned() ? AccountAccess.BANNED : AccountAccess.ALLOWED)
			.orElse(AccountAccess.GONE);
	}

}
