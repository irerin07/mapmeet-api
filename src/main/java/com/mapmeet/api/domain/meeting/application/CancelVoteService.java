package com.mapmeet.api.domain.meeting.application;

import java.time.Clock;
import java.time.LocalDateTime;

import com.mapmeet.api.domain.meeting.domain.CancelRequest;
import com.mapmeet.api.domain.meeting.domain.CancelVote;
import com.mapmeet.api.domain.meeting.repository.CancelRequestRepository;
import com.mapmeet.api.domain.meeting.repository.CancelVoteRepository;
import com.mapmeet.api.domain.meeting.repository.ParticipationRepository;
import com.mapmeet.api.domain.member.application.MemberReader;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.global.error.ApiException;
import com.mapmeet.api.global.error.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.hibernate.exception.ConstraintViolationException;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 취소 요청에 대한 참가자의 투표. 한 번만 할 수 있고 바꿀 수 없다 */
@Service
@RequiredArgsConstructor
public class CancelVoteService {

	private final Clock clock;

	private final MemberReader memberReader;

	private final MeetingLock meetingLock;

	private final ParticipationRepository participationRepository;

	private final CancelRequestRepository cancelRequestRepository;

	private final CancelVoteRepository cancelVoteRepository;

	private final CancelRequestSettler cancelRequestSettler;

	@Transactional
	public void vote(long memberId, long meetingId, long cancelRequestId, boolean agree) {
		// 트랜잭션의 첫 DB 읽기여야 한다 (MeetingLock 참고). 이 앞에 조회를 넣지 않는다
		this.meetingLock.lock(meetingId);
		Member member = this.memberReader.getActive(memberId);
		// 잠금을 기다리는 사이 시간이 다 됐을 수 있어 요청을 받은 시각이 아니라 지금 시각으로 본다
		LocalDateTime now = LocalDateTime.now(this.clock);

		if (!this.participationRepository.existsApprovedParticipant(meetingId, memberId)) {
			throw new ApiException(ErrorCode.NOT_MEETING_PARTICIPANT);
		}

		CancelRequest request = this.cancelRequestRepository.findByIdAndMeetingId(cancelRequestId, meetingId)
			.orElseThrow(() -> new ApiException(ErrorCode.CANCEL_REQUEST_NOT_FOUND));
		if (!request.acceptsVotesAt(now)) {
			throw new ApiException(ErrorCode.CANCEL_REQUEST_CLOSED);
		}

		insert(new CancelVote(request, member, agree));
		this.cancelRequestSettler.settle(request, now);
	}

	private void insert(CancelVote vote) {
		try {
			this.cancelVoteRepository.saveAndFlush(vote);
		}
		catch (DataIntegrityViolationException ex) {
			throw isAlreadyVoted(ex) ? new ApiException(ErrorCode.ALREADY_VOTED) : ex;
		}
	}

	private static boolean isAlreadyVoted(DataIntegrityViolationException ex) {
		return ex.getCause() instanceof ConstraintViolationException violation
				&& String.valueOf(violation.getConstraintName()).endsWith("uk_cancel_vote");
	}

}
