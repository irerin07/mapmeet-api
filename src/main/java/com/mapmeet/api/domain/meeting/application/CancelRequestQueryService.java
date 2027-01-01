package com.mapmeet.api.domain.meeting.application;

import com.mapmeet.api.domain.meeting.domain.CancelRequest;
import com.mapmeet.api.domain.meeting.domain.CancelVote;
import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.repository.CancelRequestRepository;
import com.mapmeet.api.domain.meeting.repository.CancelVoteRepository;
import com.mapmeet.api.domain.meeting.repository.MeetingRepository;
import com.mapmeet.api.domain.meeting.repository.ParticipationRepository;
import com.mapmeet.api.global.error.ApiException;
import com.mapmeet.api.global.error.ErrorCode;
import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 방장과 참가자가 보는 취소 요청. 누가 반대했는지 짐작할 수 있는 표 수는 알려 주지 않는다 */
@Service
@RequiredArgsConstructor
public class CancelRequestQueryService {

	private final MeetingRepository meetingRepository;

	private final ParticipationRepository participationRepository;

	private final CancelRequestRepository cancelRequestRepository;

	private final CancelVoteRepository cancelVoteRepository;

	/** 모임이 취소된 뒤에도 사유를 볼 수 있다 */
	@Transactional(readOnly = true)
	public CancelRequestDetail findLatest(long memberId, long meetingId) {
		Meeting meeting = this.meetingRepository.findById(meetingId)
			.orElseThrow(() -> new ApiException(ErrorCode.MEETING_NOT_FOUND));

		if (!meeting.isHostedBy(memberId)
				&& !this.participationRepository.existsApprovedParticipant(meetingId, memberId)) {
			throw new ApiException(ErrorCode.NOT_MEETING_PARTICIPANT);
		}

		CancelRequest request = this.cancelRequestRepository.findFirstByMeetingIdOrderByIdDesc(meetingId)
			.orElseThrow(() -> new ApiException(ErrorCode.CANCEL_REQUEST_NOT_FOUND));
		Boolean myVote = this.cancelVoteRepository.findByCancelRequestIdAndMemberId(request.getId(), memberId)
			.map(CancelVote::isAgree)
			.orElse(null);

		return new CancelRequestDetail(request, request.countsSilenceAsAgreement(), myVote);
	}

}
