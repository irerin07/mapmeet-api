package com.mapmeet.api.domain.meeting.application;

import java.time.Clock;
import java.time.LocalDateTime;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.member.application.MemberLock;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.global.error.ApiException;
import com.mapmeet.api.global.error.ErrorCode;
import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 방장의 모임 종료. 체크인 마감 시각부터 할 수 있고, 종료하지 않으면 자동 종료된다 */
@Service
@RequiredArgsConstructor
public class MeetingEndService {

	private final Clock clock;

	private final MemberLock memberLock;

	private final MeetingLock meetingLock;

	@Transactional
	public void end(long memberId, long meetingId) {
		LocalDateTime now = LocalDateTime.now(this.clock);
		// 트랜잭션의 첫 DB 읽기여야 한다 (MemberLock 참고). 이 앞에 조회를 넣지 않는다
		Member member = this.memberLock.lockActive(memberId);
		Meeting meeting = this.meetingLock.lock(meetingId);

		if (!meeting.isHostedBy(member)) {
			throw new ApiException(ErrorCode.NOT_MEETING_HOST);
		}

		if (!meeting.isActive()) {
			throw new ApiException(ErrorCode.MEETING_NOT_ACTIVE);
		}

		if (!meeting.isEndableAt(now)) {
			throw new ApiException(ErrorCode.MEETING_END_TOO_EARLY);
		}

		meeting.end(now);
	}

	/** 자동 종료. 찾은 뒤 잠그기까지 방장이 종료했으면 그 종료 시각을 그대로 둔다 */
	@Transactional
	public void endAutomatically(long meetingId, LocalDateTime now) {
		Meeting meeting = this.meetingLock.lock(meetingId);

		if (meeting.isActive()) {
			meeting.end(now);
		}
	}

}
