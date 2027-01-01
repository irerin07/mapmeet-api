package com.mapmeet.api.domain.meeting.application;

import java.time.Clock;
import java.time.LocalDateTime;

import com.mapmeet.api.domain.meeting.domain.CancelRequest;
import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.repository.CancelRequestRepository;
import com.mapmeet.api.domain.member.application.MemberReader;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.global.error.ApiException;
import com.mapmeet.api.global.error.ErrorCode;
import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 승인된 참가자가 있는 모임의 취소 요청. 참가자가 없으면 {@code MeetingCancelService}가 바로 취소한다 */
@Service
@RequiredArgsConstructor
public class CancelRequestService {

	private final Clock clock;

	private final MemberReader memberReader;

	private final MeetingLock meetingLock;

	private final CancelRequestRepository cancelRequestRepository;

	/** 승인을 기다리는 신청은 요청을 막지 않는다. 먼저 거절하게 하면 요청이 부결된 뒤에도 그 사람들은 다시 신청할 수 없다 */
	@Transactional
	public long request(long memberId, long meetingId, String reason) {
		// 트랜잭션의 첫 DB 읽기여야 한다 (MeetingLock 참고). 이 앞에 조회를 넣지 않는다
		Meeting meeting = this.meetingLock.lock(meetingId);
		Member member = this.memberReader.getActive(memberId);
		// 잠금을 기다리는 사이 집합 시각이 됐을 수 있어 요청을 받은 시각이 아니라 지금 시각으로 본다
		LocalDateTime now = LocalDateTime.now(this.clock);

		if (!meeting.isHostedBy(member)) {
			throw new ApiException(ErrorCode.NOT_MEETING_HOST);
		}

		if (!meeting.isActive()) {
			throw new ApiException(ErrorCode.MEETING_NOT_ACTIVE);
		}

		if (!meeting.hasApprovedParticipants()) {
			throw new ApiException(ErrorCode.CANCEL_REQUEST_NOT_NEEDED);
		}

		if (meeting.hasStartedAt(now)) {
			throw new ApiException(ErrorCode.CANCEL_REQUEST_TOO_LATE);
		}

		// 모임을 잠갔으므로 다른 요청이 끼어들지 못한다. 잠금을 빠뜨린 코드는 uk_cancel_request_pending이 막는다
		if (this.cancelRequestRepository.findPending(meetingId).isPresent()) {
			throw new ApiException(ErrorCode.CANCEL_REQUEST_IN_PROGRESS);
		}

		return this.cancelRequestRepository.save(CancelRequest.open(meeting, reason, now)).getId();
	}

}
