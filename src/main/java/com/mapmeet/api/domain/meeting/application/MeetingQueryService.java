package com.mapmeet.api.domain.meeting.application;

import java.time.Clock;
import java.time.LocalDateTime;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.MeetingFilter;
import com.mapmeet.api.domain.meeting.repository.MeetingRepository;
import com.mapmeet.api.global.error.ApiException;
import com.mapmeet.api.global.error.ErrorCode;
import com.mapmeet.api.global.paging.PagedResult;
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

	/** 지도 대신 보는 전체 모임 목록. 전국의 보이는 모임을 집합 시각이 가까운 순으로 */
	@Transactional(readOnly = true)
	public PagedResult<MeetingListItem> findMeetings(MeetingFilter filter, int page, int size) {
		LocalDateTime now = LocalDateTime.now(this.clock);

		return this.meetingRepository.findMeetings(now, filter, page, size).map((row) -> MeetingListItem.of(row, now));
	}

}
