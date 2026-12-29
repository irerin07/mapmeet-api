package com.mapmeet.api.domain.member.application;

import java.util.Optional;

import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.domain.member.repository.MemberRepository;
import com.mapmeet.api.global.error.ApiException;
import com.mapmeet.api.global.error.ErrorCode;
import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Component;

/**
 * 다른 도메인이 회원을 잠그지 않고 확인하는 입구. 부르는 쪽 트랜잭션에 참여한다. 저장할 때까지 회원이 그대로여야 하면 {@link MemberLock}을
 * 쓴다
 */
@Component
@RequiredArgsConstructor
public class MemberReader {

	private final MemberRepository memberRepository;

	/** 요청한 회원. 없거나 탈퇴한 회원이면 401 {@code UNAUTHORIZED} (탈퇴한 뒤에도 액세스 토큰은 만료까지 남는다) */
	public Member getActive(long memberId) {
		return findActive(memberId).orElseThrow(() -> new ApiException(ErrorCode.UNAUTHORIZED));
	}

	/** 탈퇴하지 않은 회원인지. 없는 회원이면 false */
	public boolean isActive(long memberId) {
		return findActive(memberId).isPresent();
	}

	private Optional<Member> findActive(long memberId) {
		return this.memberRepository.findById(memberId).filter((member) -> !member.isWithdrawn());
	}

}
