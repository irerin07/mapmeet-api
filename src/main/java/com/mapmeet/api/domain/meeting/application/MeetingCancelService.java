package com.mapmeet.api.domain.meeting.application;

import java.time.Clock;
import java.time.LocalDateTime;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.member.application.MemberLock;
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

	@Transactional
	public void cancel(long memberId, long meetingId) {
		// 트랜잭션의 첫 DB 읽기여야 한다 (MemberLock 참고). 이 앞에 조회를 넣지 않는다
		this.memberLock.lockActive(memberId);
		Meeting meeting = this.meetingLock.lock(meetingId);

		meeting.cancelWithoutParticipants(LocalDateTime.now(this.clock));
	}

}
