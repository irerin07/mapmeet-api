package com.mapmeet.api.domain.meeting.application;

import java.time.Clock;
import java.time.LocalDateTime;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.RecentCancels;
import com.mapmeet.api.domain.meeting.repository.MeetingRepository;
import com.mapmeet.api.domain.meeting.repository.ParticipationRepository;
import com.mapmeet.api.domain.member.application.MemberCreateRestrictor;
import com.mapmeet.api.domain.member.application.MemberReader;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.global.error.ApiException;
import com.mapmeet.api.global.error.ErrorCode;
import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionOperations;

/** 방장의 모임 취소. 승인된 참가자도, 승인을 기다리는 신청도 없는 모임만 바로 취소한다 */
@Service
@RequiredArgsConstructor
public class MeetingCancelService {

	private final Clock clock;

	private final MemberReader memberReader;

	private final MemberCreateRestrictor memberCreateRestrictor;

	private final MeetingLock meetingLock;

	private final HostCheck hostCheck;

	private final MeetingRepository meetingRepository;

	private final ParticipationRepository participationRepository;

	private final ApplicationAutoRejectService applicationAutoRejectService;

	private final TransactionOperations transactionOperations;

	/**
	 * 신청 마감이 지났으면 남은 승인 대기 신청부터 자동 거절한다. 마감 뒤에는 방장이 거절할 수 없어 취소가 막히기 때문이다. 자동 거절은 신청자의 회원
	 * 행부터 잠그므로 모임을 잠그기 전에 따로 끝낸다. 취소가 거부돼도 거절은 남으므로 방장의 요청일 때만 한다. 방장이 아니면 취소하면서 403으로
	 * 거부한다
	 */
	public void cancel(long memberId, long meetingId) {
		if (this.hostCheck.isActiveHost(memberId, meetingId)) {
			this.applicationAutoRejectService.rejectOverdueOf(meetingId, LocalDateTime.now(this.clock));
		}

		this.transactionOperations.executeWithoutResult((status) -> cancelLocked(memberId, meetingId));
	}

	private void cancelLocked(long memberId, long meetingId) {
		// 트랜잭션의 첫 DB 읽기여야 한다 (MeetingLock 참고). 이 앞에 조회를 넣지 않는다
		Meeting meeting = this.meetingLock.lock(meetingId);
		Member member = this.memberReader.getActive(memberId);
		// 잠금을 기다리는 사이 신청 마감이 지났을 수 있어 요청을 받은 시각이 아니라 지금 시각으로 본다
		LocalDateTime now = LocalDateTime.now(this.clock);

		if (!meeting.isHostedBy(member)) {
			throw new ApiException(ErrorCode.NOT_MEETING_HOST);
		}

		if (!meeting.isCancelableAt(now)) {
			throw new ApiException(ErrorCode.MEETING_NOT_ACTIVE);
		}

		if (meeting.hasApprovedParticipants()) {
			throw new ApiException(ErrorCode.CANCEL_REQUIRES_AGREEMENT);
		}

		if (this.participationRepository.existsWaitingApplication(meetingId)) {
			// 마감이 지났는데 남아 있으면 자동 거절하지 못한 신청이다. 다시 보내면 거절한 뒤 취소한다
			throw new ApiException(meeting.isApplicationClosed(now) ? ErrorCode.REQUEST_IN_PROGRESS
					: ErrorCode.PENDING_APPLICATIONS_EXIST);
		}

		meeting.cancelWithoutParticipants(now);
		restrictCreateIfExcessive(memberId, now);
	}

	/**
	 * 방금 취소한 모임까지 세어, 최근에 너무 자주 취소했으면 모임 개설을 막는다. 세려고 회원 행을 잠그지 않는다. 여러 모임을 동시에 취소하면 서로를
	 * 못 세어 제한이 걸리지 않을 수 있지만 받아들인다. 24시간 안에 다시 취소하면 그때 걸린다 (2026-12-29 사용자 결정)
	 */
	private void restrictCreateIfExcessive(long hostId, LocalDateTime now) {
		long count = this.meetingRepository.countRecentCancelsWithoutParticipants(hostId, now);

		new RecentCancels(count, now).createRestrictedUntil()
			.ifPresent((until) -> this.memberCreateRestrictor.restrictUntil(hostId, until, now));
	}

}
