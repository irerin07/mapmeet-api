package com.mapmeet.api.domain.meeting.application;

import java.time.LocalDateTime;

import com.mapmeet.api.domain.meeting.domain.CancelRequest;
import com.mapmeet.api.domain.meeting.repository.CancelRequestRepository;
import com.mapmeet.api.domain.meeting.repository.MeetingRepository;
import com.mapmeet.api.domain.meeting.repository.ParticipationRepository;
import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Component;

/**
 * 표나 참가자가 바뀔 때마다 취소 요청의 결과가 났는지 보고, 승인됐으면 모임을 취소한다. 부르는 쪽이 {@code MeetingLock}으로 모임을 잠그고
 * 부른다. 잠그지 않으면 마지막 두 표가 서로를 못 세어 결과가 나지 않는다
 */
@Component
@RequiredArgsConstructor
class CancelRequestSettler {

	private final CancelRequestRepository cancelRequestRepository;

	private final MeetingRepository meetingRepository;

	private final ParticipationRepository participationRepository;

	/** 이 모임에 진행 중인 요청이 없으면 아무것도 하지 않는다 */
	void settlePending(long meetingId, LocalDateTime now) {
		this.cancelRequestRepository.findPending(meetingId).ifPresent((request) -> settle(request, now));
	}

	void settle(CancelRequest request, LocalDateTime now) {
		long meetingId = request.getMeeting().getId();
		request.settle(this.cancelRequestRepository.tally(meetingId, request.getId()), now);

		if (request.isApproved()) {
			this.meetingRepository.cancelByAgreement(meetingId, now);
			rejectWaitingApplications(meetingId, now);
		}
	}

	/** 하나씩 거절한다. 그사이 신청자가 취소했거나 방장이 거절한 신청은 그대로 둔다 */
	private void rejectWaitingApplications(long meetingId, LocalDateTime now) {
		for (long participationId : this.participationRepository.findWaitingIds(meetingId)) {
			this.participationRepository.rejectPendingAutomatically(participationId, now);
		}
	}

}
