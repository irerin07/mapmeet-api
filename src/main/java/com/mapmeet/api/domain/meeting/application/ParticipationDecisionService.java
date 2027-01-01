package com.mapmeet.api.domain.meeting.application;

import java.time.Clock;
import java.time.LocalDateTime;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.Participation;
import com.mapmeet.api.domain.meeting.repository.CancelRequestRepository;
import com.mapmeet.api.domain.meeting.repository.MeetingRepository;
import com.mapmeet.api.domain.meeting.repository.ParticipationRepository;
import com.mapmeet.api.domain.member.application.MemberReader;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.global.error.ApiException;
import com.mapmeet.api.global.error.ErrorCode;
import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 방장의 참가 승인과 거절. 참가 방식이 바로 입장으로 바뀐 모임에 남은 승인 대기 신청도 다룬다 */
@Service
@RequiredArgsConstructor
public class ParticipationDecisionService {

	private final Clock clock;

	private final MemberReader memberReader;

	private final MeetingLock meetingLock;

	private final MeetingRepository meetingRepository;

	private final ParticipationRepository participationRepository;

	private final CancelRequestRepository cancelRequestRepository;

	/**
	 * 신청할 때가 아니라 지금의 참가 조건과 정원으로 본다. 승인하지 못한 신청은 승인 대기로 남는다. 방장이 조건을 고치는 사이 옛 조건으로 승인하지
	 * 않도록 모임을 잠근다
	 */
	@Transactional
	public void approve(long memberId, long meetingId, long participationId) {
		LocalDateTime now = LocalDateTime.now(this.clock);
		// 트랜잭션의 첫 DB 읽기여야 한다 (MeetingLock 참고). 이 앞에 조회를 넣지 않는다
		Meeting meeting = this.meetingLock.lock(meetingId);
		Participation participation = getPending(memberId, meeting, participationId, now);
		Member applicant = participation.getMember();

		// 곧 없어질 수 있는 모임에 사람을 들이지 않고, 투표하는 사이 대상이 늘지 않게 한다. 거절은 막지 않는다 (2027-01-01 사용자 결정)
		if (this.cancelRequestRepository.existsPending(meetingId)) {
			throw new ApiException(ErrorCode.CANCEL_REQUEST_IN_PROGRESS);
		}

		// 신청한 뒤 탈퇴했거나 제재를 받은 회원이다. 제재 사실이 드러나지 않게 방장에게 이유는 알리지 않는다
		if (applicant.isWithdrawn() || applicant.isBanned() || applicant.isRestrictedAt(now)) {
			throw new ApiException(ErrorCode.APPLICANT_NOT_AVAILABLE);
		}

		if (!meeting.accepts(applicant)) {
			throw new ApiException(ErrorCode.APPLICANT_NOT_ELIGIBLE);
		}

		if (this.meetingRepository.takeSeat(meeting.getId()) == 0) {
			throw new ApiException(ErrorCode.MEETING_FULL);
		}

		// 거절과 신청자의 취소는 모임을 잠그지 않으므로 그사이 끝났을 수 있다. 그러면 차지한 자리도 함께 되돌린다
		if (this.participationRepository.approvePending(participationId, now) == 0) {
			throw new ApiException(ErrorCode.PARTICIPATION_NOT_PENDING);
		}
	}

	/** 거절된 회원은 이 모임에 다시 신청할 수 없다. 자리를 건드리지 않으므로 모임을 잠그지 않는다 */
	@Transactional
	public void reject(long memberId, long meetingId, long participationId) {
		LocalDateTime now = LocalDateTime.now(this.clock);
		Meeting meeting = this.meetingRepository.findById(meetingId)
			.orElseThrow(() -> new ApiException(ErrorCode.MEETING_NOT_FOUND));
		getPending(memberId, meeting, participationId, now);

		// 확인한 뒤 자동 거절되거나 신청자가 취소했다
		if (this.participationRepository.rejectPending(participationId, now) == 0) {
			throw new ApiException(ErrorCode.PARTICIPATION_NOT_PENDING);
		}
	}

	/** 방장이 지금 결정할 수 있는 신청을 돌려준다 */
	private Participation getPending(long memberId, Meeting meeting, long participationId, LocalDateTime now) {
		Member member = this.memberReader.getActive(memberId);
		if (!meeting.isHostedBy(member)) {
			throw new ApiException(ErrorCode.NOT_MEETING_HOST);
		}

		Participation participation = this.participationRepository
			.findByIdAndMeetingId(participationId, meeting.getId())
			.orElseThrow(() -> new ApiException(ErrorCode.PARTICIPATION_NOT_FOUND));

		if (!participation.isPending()) {
			throw new ApiException(ErrorCode.PARTICIPATION_NOT_PENDING);
		}

		if (!meeting.isActive()) {
			throw new ApiException(ErrorCode.MEETING_NOT_ACTIVE);
		}

		// 마감 시각까지 결정하지 않은 신청은 자동 거절된다. 자동 거절 작업이 아직 돌지 않았어도 결과가 달라지면 안 된다
		if (meeting.isApplicationClosed(now)) {
			throw new ApiException(ErrorCode.APPLICATION_CLOSED);
		}

		return participation;
	}

}
