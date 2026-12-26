package com.mapmeet.api.domain.meeting.application;

import java.time.Clock;
import java.time.LocalDateTime;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.Participation;
import com.mapmeet.api.domain.meeting.repository.MeetingRepository;
import com.mapmeet.api.domain.meeting.repository.ParticipationRepository;
import com.mapmeet.api.domain.member.application.MemberLock;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.global.error.ApiException;
import com.mapmeet.api.global.error.ErrorCode;
import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 참가자의 참가 취소. 승인을 기다리는 신청과 승인된 참가를 모두 다룬다 */
@Service
@RequiredArgsConstructor
public class ParticipationCancelService {

	private final Clock clock;

	private final MemberLock memberLock;

	private final MeetingLock meetingLock;

	private final MeetingRepository meetingRepository;

	private final ParticipationRepository participationRepository;

	private final LateCancelRecorder lateCancelRecorder;

	/** 회원 행 → 모임 행 순으로 잠근다. 취소 연타와, 취소하는 사이 들어온 방장의 승인을 한 줄로 세운다 */
	@Transactional
	public void cancel(long memberId, long meetingId) {
		LocalDateTime now = LocalDateTime.now(this.clock);
		// 트랜잭션의 첫 DB 읽기여야 한다 (MemberLock 참고). 이 앞에 조회를 넣지 않는다
		Member member = this.memberLock.lockActive(memberId);
		Meeting meeting = this.meetingLock.lock(meetingId);

		// 방장이 빠지면 모임이 없어진다. 방장은 모임 취소 규칙을 따른다
		if (meeting.isHostedBy(member)) {
			throw new ApiException(ErrorCode.HOST_CANNOT_CANCEL_PARTICIPATION);
		}

		Participation participation = this.participationRepository.findInProgress(meeting.getId(), member.getId())
			.orElseThrow(() -> new ApiException(ErrorCode.PARTICIPATION_NOT_FOUND));

		// 승인 대기 신청은 정원에 세지 않았으므로 비울 자리가 없다
		if (!participation.isPending()) {
			this.meetingRepository.releaseSeat(meeting.getId());
		}

		participation.cancel(now);

		if (participation.isLateCancel()) {
			this.lateCancelRecorder.recordLateCancel(participation);
		}
	}

}
