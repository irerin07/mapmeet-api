package com.mapmeet.api.domain.member.application;

import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.domain.member.repository.MemberRepository;
import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Component;

/** 다른 도메인이 회원을 잠그지 않고 확인하는 입구. 부르는 쪽 트랜잭션에 참여한다. 확인한 값으로 저장할 때는 {@link MemberLock}을 쓴다 */
@Component
@RequiredArgsConstructor
public class MemberReader {

	private final MemberRepository memberRepository;

	/** 탈퇴하지 않은 회원인지. 없는 회원이면 false */
	public boolean isActive(long memberId) {
		return this.memberRepository.findById(memberId).filter((member) -> !member.isWithdrawn()).isPresent();
	}

}
