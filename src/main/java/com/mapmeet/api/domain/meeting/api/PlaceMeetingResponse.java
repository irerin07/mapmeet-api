package com.mapmeet.api.domain.meeting.api;

import java.time.LocalDateTime;

import com.mapmeet.api.domain.meeting.application.PlaceMeeting;
import com.mapmeet.api.domain.meeting.domain.PlaceMeetingRow;

/** 장소의 모임 목록 한 줄. capacity가 null이면 정원 제한 없음. applicationClosed는 서버 시각 기준 신청 마감 여부 */
public record PlaceMeetingResponse(Long meetingId, String title, MeetingCategoryResponse category, LocalDateTime meetAt,
		Integer capacity, Integer approvedCount, String status, boolean applicationClosed) {

	static PlaceMeetingResponse from(PlaceMeeting meeting) {
		PlaceMeetingRow row = meeting.row();

		return new PlaceMeetingResponse(row.getId(), row.getTitle(),
				new MeetingCategoryResponse(row.getCategoryCode(), row.getCategoryName()), row.getMeetAt(),
				row.getCapacity(), row.getApprovedCount(), row.getStatus(), meeting.applicationClosed());
	}

}
