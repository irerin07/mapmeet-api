package com.mapmeet.api.domain.meeting.application;

import java.time.Clock;
import java.time.LocalDateTime;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.repository.MeetingRepository;
import com.mapmeet.api.domain.member.application.MemberReader;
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

	private final MemberReader memberReader;

	private final MeetingRepository meetingRepository;

	/** 종료할 수 있는 때(체크인 마감 뒤)에는 일정을 고칠 수 없으므로, 모임을 잠그지 않고 확인해도 그사이 달라지지 않는다 */
	@Transactional
	public void end(long memberId, long meetingId) {
		LocalDateTime now = LocalDateTime.now(this.clock);
		Meeting meeting = this.meetingRepository.findById(meetingId)
			.orElseThrow(() -> new ApiException(ErrorCode.MEETING_NOT_FOUND));
		Member member = this.memberReader.getActive(memberId);

		if (!meeting.isHostedBy(member)) {
			throw new ApiException(ErrorCode.NOT_MEETING_HOST);
		}

		if (!meeting.isActive()) {
			throw new ApiException(ErrorCode.MEETING_NOT_ACTIVE);
		}

		if (!meeting.isEndableAt(now)) {
			throw new ApiException(ErrorCode.MEETING_END_TOO_EARLY);
		}

		// 확인한 뒤 자동 종료됐거나 방장의 다른 요청이 먼저 끝냈다
		if (this.meetingRepository.endActive(meetingId, now) == 0) {
			throw new ApiException(ErrorCode.MEETING_NOT_ACTIVE);
		}
	}

	/** 자동 종료. 찾은 뒤 종료하기까지 방장이 종료했으면 그 종료 시각을 그대로 둔다 */
	@Transactional
	public void endAutomatically(long meetingId, LocalDateTime now) {
		this.meetingRepository.endActive(meetingId, now);
	}

}
