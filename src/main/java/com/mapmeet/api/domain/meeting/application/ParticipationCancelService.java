package com.mapmeet.api.domain.meeting.application;

import java.time.Clock;
import java.time.LocalDateTime;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.Participation;
import com.mapmeet.api.domain.meeting.repository.MeetingRepository;
import com.mapmeet.api.domain.meeting.repository.ParticipationRepository;
import com.mapmeet.api.domain.member.application.MemberReader;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.global.error.ApiException;
import com.mapmeet.api.global.error.ErrorCode;
import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionOperations;

/** 참가자의 참가 취소. 승인을 기다리는 신청과 승인된 참가를 모두 다룬다 */
@Service
@RequiredArgsConstructor
public class ParticipationCancelService {

	private final Clock clock;

	private final MemberReader memberReader;

	private final MeetingLock meetingLock;

	private final MeetingRepository meetingRepository;

	private final ParticipationRepository participationRepository;

	private final LateCancelRecorder lateCancelRecorder;

	private final CancelRequestSettler cancelRequestSettler;

	private final CancelRequestExpiryService cancelRequestExpiryService;

	private final TransactionOperations transactionOperations;

	/**
	 * 승인 대기 신청은 자리를 차지하지 않으므로 모임을 잠그지 않고 취소한다. 승인된 참가이거나 취소하는 사이 승인됐으면, 모임을 잠그고 처음부터 다시
	 * 확인한 뒤 자리를 비운다. 트랜잭션을 나누는 까닭은 앞의 조회가 본 옛 값을 잠근 뒤에도 계속 보게 되기 때문이다.
	 * <p>
	 * 시간이 다 된 취소 요청은 나가기 전의 참가자로 먼저 결과를 낸다. 나간 뒤에 내면 반대한 사람의 표가 빠져 결과가 뒤집힌다
	 */
	public void cancel(long memberId, long meetingId) {
		LocalDateTime now = LocalDateTime.now(this.clock);
		boolean canceled = Boolean.TRUE
			.equals(this.transactionOperations.execute((status) -> cancelIfPending(memberId, meetingId, now)));

		if (!canceled) {
			this.cancelRequestExpiryService.closeExpiredOf(meetingId, now);
			this.transactionOperations.executeWithoutResult((status) -> cancelLocked(memberId, meetingId, now));
		}
	}

	private boolean cancelIfPending(long memberId, long meetingId, LocalDateTime now) {
		Meeting meeting = this.meetingRepository.findById(meetingId)
			.orElseThrow(() -> new ApiException(ErrorCode.MEETING_NOT_FOUND));
		Participation participation = getCancelable(memberId, meeting, now);

		return participation.isPending() && this.participationRepository.cancelPending(participation.getId(), now) > 0;
	}

	private void cancelLocked(long memberId, long meetingId, LocalDateTime now) {
		// 트랜잭션의 첫 DB 읽기여야 한다 (MeetingLock 참고). 이 앞에 조회를 넣지 않는다
		Meeting meeting = this.meetingLock.lock(meetingId);
		Participation participation = getCancelable(memberId, meeting, now);

		if (participation.isPending()) {
			// 모임을 잠갔으므로 승인될 수는 없다. 0이면 그사이 거절됐거나 이 회원의 다른 요청이 먼저 취소했다
			if (this.participationRepository.cancelPending(participation.getId(), now) == 0) {
				throw new ApiException(ErrorCode.PARTICIPATION_NOT_FOUND);
			}

			return;
		}

		this.meetingRepository.releaseSeat(meetingId);
		participation.cancel(now);

		if (participation.isLateCancel()) {
			this.lateCancelRecorder.recordLateCancel(participation);
		}

		// 나간 사람을 빼면 남은 참가자의 과반이 정해질 수 있다
		this.cancelRequestSettler.settlePending(meetingId, now);
	}

	/** 이 회원이 지금 취소할 수 있는 신청이나 참가를 돌려준다 */
	private Participation getCancelable(long memberId, Meeting meeting, LocalDateTime now) {
		Member member = this.memberReader.getActive(memberId);

		// 방장이 빠지면 모임이 없어진다. 방장은 모임 취소 규칙을 따른다
		if (meeting.isHostedBy(member)) {
			throw new ApiException(ErrorCode.HOST_CANNOT_CANCEL_PARTICIPATION);
		}

		Participation participation = this.participationRepository.findInProgress(meeting.getId(), memberId)
			.orElseThrow(() -> new ApiException(ErrorCode.PARTICIPATION_NOT_FOUND));

		if (!meeting.isActive()) {
			throw new ApiException(ErrorCode.MEETING_NOT_ACTIVE);
		}

		// 마감 때까지 승인받지 못한 신청은 자동 거절된다. 자동 거절 작업이 아직 돌지 않았어도 이미 거절된 것으로 본다
		if (participation.isOverdueAt(now)) {
			throw new ApiException(ErrorCode.APPLICATION_CLOSED);
		}

		if (!meeting.isParticipationCancelableAt(now)) {
			throw new ApiException(ErrorCode.PARTICIPATION_CANCEL_CLOSED);
		}

		return participation;
	}

}
