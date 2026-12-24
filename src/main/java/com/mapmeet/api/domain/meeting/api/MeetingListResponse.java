package com.mapmeet.api.domain.meeting.api;

import java.time.LocalDateTime;

import com.mapmeet.api.domain.meeting.application.MeetingListItem;
import com.mapmeet.api.domain.meeting.domain.PlaceMeetingRow;

/** 전체 모임 목록 한 줄. capacity가 null이면 정원 제한 없음. applicationClosed는 서버 시각 기준 신청 마감 여부 */
public record MeetingListResponse(Long meetingId, String title, MeetingCategoryResponse category,
		MeetingListPlaceResponse place, LocalDateTime meetAt, Integer capacity, Integer approvedCount, String status,
		boolean applicationClosed) {

	static MeetingListResponse from(MeetingListItem item) {
		PlaceMeetingRow meeting = item.row().getMeeting();

		return new MeetingListResponse(meeting.getId(), meeting.getTitle(),
				new MeetingCategoryResponse(meeting.getCategoryCode(), meeting.getCategoryName()),
				MeetingListPlaceResponse.from(item.row()), meeting.getMeetAt(), meeting.getCapacity(),
				meeting.getApprovedCount(), meeting.getStatus(), item.applicationClosed());
	}

}
