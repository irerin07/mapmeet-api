package com.mapmeet.api.domain.meeting.application;

import java.time.Clock;
import java.time.LocalDateTime;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.repository.ParticipationRepository;
import com.mapmeet.api.domain.member.application.MemberLock;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.global.error.ApiException;
import com.mapmeet.api.global.error.ErrorCode;
import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 방장의 모임 취소 */
@Service
@RequiredArgsConstructor
public class MeetingCancelService {

	private final Clock clock;

	private final MemberLock memberLock;

	private final MeetingLock meetingLock;

	private final ParticipationRepository participationRepository;

	@Transactional
	public void cancel(long memberId, long meetingId) {
		// 트랜잭션의 첫 DB 읽기여야 한다 (MemberLock 참고). 이 앞에 조회를 넣지 않는다
		Member member = this.memberLock.lockActive(memberId);
		Meeting meeting = this.meetingLock.lock(meetingId);

		if (!meeting.isHostedBy(member)) {
			throw new ApiException(ErrorCode.NOT_MEETING_HOST);
		}

		if (!meeting.isActive()) {
			throw new ApiException(ErrorCode.MEETING_NOT_ACTIVE);
		}

		if (meeting.hasApprovedParticipants()) {
			throw new ApiException(ErrorCode.CANCEL_REQUIRES_AGREEMENT);
		}

		if (this.participationRepository.existsWaitingApplication(meetingId)) {
			throw new ApiException(ErrorCode.PENDING_APPLICATIONS_EXIST);
		}

		meeting.cancelWithoutParticipants(LocalDateTime.now(this.clock));
	}

}
