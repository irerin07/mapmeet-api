package com.mapmeet.api.domain.member.application;

import java.time.LocalDateTime;

import com.mapmeet.api.domain.member.repository.MemberRepository;
import com.mapmeet.api.global.error.ApiException;
import com.mapmeet.api.global.error.ErrorCode;
import lombok.RequiredArgsConstructor;

import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.stereotype.Component;

/** 다른 도메인이 회원의 모임 개설을 막는 입구. 부르는 쪽 트랜잭션에 참여한다 */
@Component
@RequiredArgsConstructor
public class MemberCreateRestrictor {

	private final MemberRepository memberRepository;

	/**
	 * until까지 모임을 열지 못하게 한다. 이미 더 늦은 제한이 있으면 그대로 둔다. 같은 회원의 다른 요청을 3초 넘게 기다리면 409
	 * {@code REQUEST_IN_PROGRESS}
	 */
	public void restrictUntil(long memberId, LocalDateTime until, LocalDateTime now) {
		try {
			this.memberRepository.restrictCreateUntil(memberId, until, now);
		}
		catch (PessimisticLockingFailureException ex) {
			throw new ApiException(ErrorCode.REQUEST_IN_PROGRESS);
		}
	}

}
