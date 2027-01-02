package com.mapmeet.api.domain.member.application;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.global.error.ApiException;
import com.mapmeet.api.global.error.ErrorCode;
import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionOperations;

/** 비밀번호를 확인한 회원을 탈퇴시킨다. 비밀번호 비교는 {@code WithdrawalService}가 이 트랜잭션 밖에서 먼저 끝낸다 */
@Service
@RequiredArgsConstructor
public class WithdrawalCompleteService {

	private final Clock clock;

	private final MemberLock memberLock;

	private final UnfinishedMeetingChecker unfinishedMeetingChecker;

	private final MemberWithdrawer memberWithdrawer;

	private final TransactionOperations transactionOperations;

	/**
	 * checkedPasswordHash는 탈퇴가 비교한 해시다. 그사이 먼저 탈퇴했으면 401, 영구 정지됐으면 403, 비밀번호나 신청한 모임의 마감이
	 * 바뀌었으면 409. 신청 마감이 지났는지는 끝까지 한 시각으로 본다. 잠근 뒤의 시각으로 다시 보면 그사이 마감된 모임은 잠그지 않은 채 지나친다
	 */
	public void withdraw(long memberId, String checkedPasswordHash) {
		LocalDateTime now = LocalDateTime.now(this.clock);
		List<Long> meetingIds = this.unfinishedMeetingChecker.findMeetingIdsWithOverdueApplication(memberId, now);

		this.transactionOperations
			.executeWithoutResult((status) -> withdrawLocked(memberId, checkedPasswordHash, meetingIds, now));
	}

	private void withdrawLocked(long memberId, String checkedPasswordHash, List<Long> meetingIds, LocalDateTime now) {
		// 마감이 지난 신청은 탈퇴를 막지 않는다. 마감 전에 온 승인이 그 신청을 나중에 승인하면 탈퇴한 회원이 참가자로 남는다
		this.unfinishedMeetingChecker.lockMeetings(meetingIds);
		// 신청도 회원을 잠그고 저장하므로, 먼저 잠가야 앞선 신청이 끝난 뒤의 모임을 본다
		Member member = this.memberLock.lockActive(memberId);
		if (member.isBanned()) {
			throw new ApiException(ErrorCode.BANNED_MEMBER);
		}

		if (!checkedPasswordHash.equals(member.getPasswordHash())) {
			throw new ApiException(ErrorCode.REQUEST_IN_PROGRESS);
		}

		// 회원을 기다리는 사이 방장이 앞당긴 마감이 저장되면 잠그지 않은 모임이 새로 나온다. 다시 보내면 그 모임까지 잠근다
		if (!meetingIds
			.containsAll(this.unfinishedMeetingChecker.findMeetingIdsWithOverdueApplication(memberId, now))) {
			throw new ApiException(ErrorCode.REQUEST_IN_PROGRESS);
		}

		this.memberWithdrawer.withdraw(member, now);
	}

}
