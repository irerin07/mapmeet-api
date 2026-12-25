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

/** 방장의 참가 승인과 거절. 참가 방식이 바로 입장으로 바뀐 모임에 남은 승인 대기 신청도 다룬다 */
@Service
@RequiredArgsConstructor
public class ParticipationDecisionService {

	private final Clock clock;

	private final MemberLock memberLock;

	private final MeetingLock meetingLock;

	private final MeetingRepository meetingRepository;

	private final ParticipationRepository participationRepository;

	/** 신청할 때가 아니라 지금의 참가 조건과 정원으로 본다. 승인하지 못한 신청은 승인 대기로 남는다 */
	@Transactional
	public void approve(long memberId, long meetingId, long participationId) {
		LocalDateTime now = LocalDateTime.now(this.clock);
		Participation participation = lockPending(memberId, meetingId, participationId, now);
		Meeting meeting = participation.getMeeting();
		Member applicant = participation.getMember();

		// 신청한 뒤 제재를 받은 회원이다. 제재 사실이 드러나지 않게 방장에게 이유는 알리지 않는다
		if (applicant.isBanned() || applicant.isRestrictedAt(now)) {
			throw new ApiException(ErrorCode.APPLICANT_NOT_AVAILABLE);
		}

		if (!meeting.accepts(applicant)) {
			throw new ApiException(ErrorCode.APPLICANT_NOT_ELIGIBLE);
		}

		if (this.meetingRepository.takeSeat(meeting.getId()) == 0) {
			throw new ApiException(ErrorCode.MEETING_FULL);
		}

		participation.approve(now);
	}

	/** 거절된 회원은 이 모임에 다시 신청할 수 없다 */
	@Transactional
	public void reject(long memberId, long meetingId, long participationId) {
		LocalDateTime now = LocalDateTime.now(this.clock);

		lockPending(memberId, meetingId, participationId, now).reject(now);
	}

	/**
	 * 방장 회원 행 → 모임 행 순으로 잠그고 결정할 수 있는 신청을 돌려준다. 같은 모임의 결정은 한 번에 하나씩 하므로 같은 신청을 두 번 처리하지
	 * 않는다
	 */
	private Participation lockPending(long memberId, long meetingId, long participationId, LocalDateTime now) {
		// 트랜잭션의 첫 DB 읽기여야 한다 (MemberLock 참고). 이 앞에 조회를 넣지 않는다
		Member member = this.memberLock.lockActive(memberId);
		Meeting meeting = this.meetingLock.lock(meetingId);

		if (!meeting.isHostedBy(member)) {
			throw new ApiException(ErrorCode.NOT_MEETING_HOST);
		}

		Participation participation = this.participationRepository.findByIdAndMeetingId(participationId, meetingId)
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
