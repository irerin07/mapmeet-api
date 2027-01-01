package com.mapmeet.api.domain.meeting.application;

import java.time.LocalDateTime;

import com.mapmeet.api.domain.meeting.domain.CancelRequest;
import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.RecentAgreedCancels;
import com.mapmeet.api.domain.meeting.repository.CancelRequestRepository;
import com.mapmeet.api.domain.meeting.repository.MeetingRepository;
import com.mapmeet.api.domain.meeting.repository.ParticipationRepository;
import com.mapmeet.api.domain.member.application.MemberCreateRestrictor;
import com.mapmeet.api.domain.member.domain.Member;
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

	private final MemberCreateRestrictor memberCreateRestrictor;

	private final CreateRestrictionRecorder createRestrictionRecorder;

	/** 이 모임에 진행 중인 요청이 없으면 아무것도 하지 않는다 */
	void settlePending(long meetingId, LocalDateTime now) {
		this.cancelRequestRepository.findPending(meetingId).ifPresent((request) -> settle(request, now));
	}

	void settle(CancelRequest request, LocalDateTime now) {
		Meeting meeting = request.getMeeting();
		request.settle(this.cancelRequestRepository.tally(meeting.getId(), request.getId()), now);

		if (request.isApproved()) {
			this.meetingRepository.cancelByAgreement(meeting.getId(), now);
			rejectWaitingApplications(meeting.getId(), now);
			restrictCreateIfExcessive(meeting.getHost(), now);
		}
	}

	/** 하나씩 거절한다. 그사이 신청자가 취소했거나 방장이 거절한 신청은 그대로 둔다 */
	private void rejectWaitingApplications(long meetingId, LocalDateTime now) {
		for (long participationId : this.participationRepository.findWaitingIds(meetingId)) {
			this.participationRepository.rejectPendingAutomatically(participationId, now);
		}
	}

	/**
	 * 방금 취소한 모임까지 센다. 기록을 넣으면 DB가 회원 행을 공유 잠금으로 잡으므로, 회원을 바꾸는 일을 먼저 한다. 순서를 바꾸면 같은 방장의 두
	 * 모임이 함께 취소될 때 서로 기다린다
	 */
	private void restrictCreateIfExcessive(Member host, LocalDateTime now) {
		long count = this.meetingRepository.countRecentCancelsByAgreement(host.getId(), now);

		new RecentAgreedCancels(count, now).createRestrictedUntil().ifPresent((until) -> {
			this.memberCreateRestrictor.restrictUntil(host.getId(), until, now);
			this.createRestrictionRecorder.recordCreateRestriction(host, now, until);
		});
	}

}
