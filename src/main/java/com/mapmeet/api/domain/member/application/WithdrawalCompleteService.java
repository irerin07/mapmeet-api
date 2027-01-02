package com.mapmeet.api.domain.member.application;

import java.time.Clock;
import java.time.LocalDateTime;

import com.mapmeet.api.domain.member.domain.Member;
import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 비밀번호를 확인한 회원을 탈퇴시킨다. 비밀번호 비교는 {@code WithdrawalService}가 이 트랜잭션 밖에서 먼저 끝낸다 */
@Service
@RequiredArgsConstructor
public class WithdrawalCompleteService {

	private final Clock clock;

	private final MemberLock memberLock;

	private final MemberWithdrawer memberWithdrawer;

	@Transactional
	public void withdraw(long memberId) {
		// 신청도 회원을 잠그고 저장하므로, 먼저 잠가야 앞선 신청이 끝난 뒤의 모임을 본다
		Member member = this.memberLock.lockActive(memberId);

		this.memberWithdrawer.withdraw(member, LocalDateTime.now(this.clock));
	}

}
