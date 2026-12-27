package com.mapmeet.api.domain.meeting.application;

import java.time.Clock;
import java.time.LocalDateTime;

import com.mapmeet.api.domain.meeting.domain.ApplicationHistory;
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

/** 참가 신청. 승인제 모임이면 승인 대기로 남고, 바로 입장 모임이면 그 자리에서 승인되어 정원에 든다 */
@Service
@RequiredArgsConstructor
public class ParticipationApplyService {

	private final Clock clock;

	private final MemberLock memberLock;

	private final MeetingLock meetingLock;

	private final MeetingRepository meetingRepository;

	private final ParticipationRepository participationRepository;

	/**
	 * 회원 행 → 모임 행 순으로 잠근다. 회원 행은 같은 회원의 신청 연타를 한 줄로 세우고, 모임 행은 방장이 모임을 고치는 사이 옛 조건으로 신청이
	 * 들어가는 것을 막는다
	 */
	@Transactional
	public Participation apply(long memberId, long meetingId) {
		LocalDateTime now = LocalDateTime.now(this.clock);
		// 트랜잭션의 첫 DB 읽기여야 한다 (MemberLock 참고). 이 앞에 조회를 넣지 않는다
		Member member = this.memberLock.lockActive(memberId);
		Meeting meeting = this.meetingLock.lock(meetingId);

		if (meeting.isHostedBy(member)) {
			throw new ApiException(ErrorCode.HOST_CANNOT_APPLY);
		}

		checkCanParticipate(member, now);
		checkHistory(meeting, member, now);
		checkAcceptingApplications(meeting, now);

		if (!meeting.accepts(member)) {
			throw new ApiException(ErrorCode.PARTICIPATION_CONDITION_NOT_MET);
		}

		Participation participation = Participation.request(meeting, member);
		// 승인 대기로 남으면 정원에 세지 않는다. 바로 입장은 지금 자리를 차지한다
		if (!participation.isPending() && this.meetingRepository.takeSeat(meeting.getId()) == 0) {
			throw new ApiException(ErrorCode.MEETING_FULL);
		}

		return this.participationRepository.save(participation);
	}

	/** 영구 정지, 참가 제한(7일·30일) 중이면 신청할 수 없다. 개설 제한은 참가를 막지 않는다 */
	private void checkCanParticipate(Member member, LocalDateTime now) {
		if (member.isBanned()) {
			throw new ApiException(ErrorCode.BANNED_MEMBER);
		}

		if (member.isRestrictedAt(now)) {
			throw new ApiException(ErrorCode.MEMBER_RESTRICTED);
		}
	}

	/** 모임 상태보다 먼저 본다. 이미 참가한 사람에게 '정원이 찼다'고 알리지 않게 한다. 회원 행을 잠갔으므로 조회한 뒤 저장해도 겹치지 않는다 */
	private void checkHistory(Meeting meeting, Member member, LocalDateTime now) {
		ApplicationHistory history = new ApplicationHistory(
				this.participationRepository.findStatusesExceptAutoRejected(meeting.getId(), member.getId(), now));

		if (history.isInProgress()) {
			throw new ApiException(ErrorCode.ALREADY_APPLIED);
		}

		if (history.isRejected()) {
			throw new ApiException(ErrorCode.REAPPLY_REJECTED);
		}

		if (history.isCancelLimitReached()) {
			throw new ApiException(ErrorCode.REAPPLY_CANCEL_LIMIT);
		}
	}

	/** 승인제 모임도 정원이 차면 모집중이 아니므로 신청을 받지 않는다 */
	private void checkAcceptingApplications(Meeting meeting, LocalDateTime now) {
		if (!meeting.isActive()) {
			throw new ApiException(ErrorCode.MEETING_NOT_ACTIVE);
		}

		// 지도에는 안 나오지만 모임 주소를 아는 사람이 신청할 수 있다
		if (!meeting.getPlace().isActive()) {
			throw new ApiException(ErrorCode.MEETING_PLACE_HIDDEN);
		}

		if (meeting.isApplicationClosed(now)) {
			throw new ApiException(ErrorCode.APPLICATION_CLOSED);
		}

		if (meeting.isFull()) {
			throw new ApiException(ErrorCode.MEETING_FULL);
		}
	}

}
