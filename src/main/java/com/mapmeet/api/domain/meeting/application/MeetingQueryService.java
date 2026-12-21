package com.mapmeet.api.domain.meeting.application;

import java.time.Clock;
import java.time.LocalDateTime;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.repository.MeetingRepository;
import com.mapmeet.api.global.error.ApiException;
import com.mapmeet.api.global.error.ErrorCode;
import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 모임 조회 */
@Service
@RequiredArgsConstructor
public class MeetingQueryService {

	private final MeetingRepository meetingRepository;

	private final Clock clock;

	/** 모임 상세. 취소·종료된 모임도 참가자가 다시 볼 수 있게 준다. 없으면 404 {@code MEETING_NOT_FOUND} */
	@Transactional(readOnly = true)
	public MeetingDetail getDetail(long meetingId) {
		Meeting meeting = this.meetingRepository.findDetailById(meetingId)
			.orElseThrow(() -> new ApiException(ErrorCode.MEETING_NOT_FOUND));

		return new MeetingDetail(meeting, meeting.isApplicationClosed(LocalDateTime.now(this.clock)));
	}

}
