package com.mapmeet.api.domain.meeting.application;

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

/** 참가 신청. 승인제 모임이면 승인 대기로 남는다 */
@Service
@RequiredArgsConstructor
public class ParticipationApplyService {

	private final MemberLock memberLock;

	private final MeetingRepository meetingRepository;

	private final ParticipationRepository participationRepository;

	/** 회원 행 → 모임 행 순으로 잠근다. 모임 행을 잠가야 방장이 모임을 고치는 사이 옛 조건으로 신청이 들어가지 않는다 */
	@Transactional
	public Participation apply(long memberId, long meetingId) {
		// 트랜잭션의 첫 DB 읽기여야 한다 (MemberLock 참고). 이 앞에 조회를 넣지 않는다
		Member member = this.memberLock.lockActive(memberId);
		Meeting meeting = this.meetingRepository.findByIdForUpdate(meetingId)
			.orElseThrow(() -> new ApiException(ErrorCode.MEETING_NOT_FOUND));

		return this.participationRepository.save(Participation.request(meeting, member));
	}

}
