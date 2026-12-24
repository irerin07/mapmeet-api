package com.mapmeet.api.domain.meeting.api;

import java.time.LocalDateTime;

import com.mapmeet.api.domain.meeting.application.MyMeetingItem;
import com.mapmeet.api.domain.meeting.domain.Attendance;
import com.mapmeet.api.domain.meeting.domain.MyMeetingPhase;
import com.mapmeet.api.domain.meeting.domain.ParticipationRole;
import com.mapmeet.api.domain.meeting.domain.ParticipationStatus;

/**
 * 내 모임·지난 모임 목록 한 줄. 전체 모임 목록과 같은 필드에 단계와 내 역할·신청 상태·출석 결과를 붙인다. attendance가 null이면 판정 전
 */
public record MyMeetingResponse(Long meetingId, String title, MeetingCategoryResponse category,
		MeetingListPlaceResponse place, LocalDateTime meetAt, Integer capacity, Integer approvedCount, String status,
		boolean applicationClosed, MyMeetingPhase phase, ParticipationRole role,
		ParticipationStatus participationStatus, Attendance attendance) {

	static MyMeetingResponse from(MyMeetingItem item) {
		MeetingListResponse meeting = MeetingListResponse.from(item.meeting());

		return new MyMeetingResponse(meeting.meetingId(), meeting.title(), meeting.category(), meeting.place(),
				meeting.meetAt(), meeting.capacity(), meeting.approvedCount(), meeting.status(),
				meeting.applicationClosed(), item.row().phase(), item.row().role(), item.row().participationStatus(),
				item.row().attendance());
	}

}
