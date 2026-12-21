package com.mapmeet.api.domain.meeting.api;

import java.time.LocalDateTime;
import java.util.Set;

import com.mapmeet.api.domain.category.domain.Category;
import com.mapmeet.api.domain.meeting.application.MeetingDetail;
import com.mapmeet.api.domain.meeting.domain.AgeBand;
import com.mapmeet.api.domain.meeting.domain.GenderCondition;
import com.mapmeet.api.domain.meeting.domain.JoinType;
import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.MeetingStatus;

/**
 * 모임 상세. capacity가 null이면 정원 제한 없음, ageBands가 비면 연령 무관. applicationClosed는 서버 시각 기준 신청 마감
 * 여부
 */
public record MeetingDetailResponse(Long meetingId, String title, String description, MeetingCategoryResponse category,
		MeetingPlaceResponse place, MeetingHostResponse host, LocalDateTime meetAt, Integer capacity, int approvedCount,
		JoinType joinType, GenderCondition genderCondition, Set<AgeBand> ageBands, LocalDateTime cancelDeadlineAt,
		LocalDateTime checkinStartAt, LocalDateTime checkinEndAt, MeetingStatus status, boolean applicationClosed,
		String kakaoMapUrl) {

	static MeetingDetailResponse from(MeetingDetail detail) {
		Meeting meeting = detail.meeting();
		Category category = meeting.getCategory();

		return new MeetingDetailResponse(meeting.getId(), meeting.getTitle(), meeting.getDescription(),
				new MeetingCategoryResponse(category.getCode(), category.getName()),
				MeetingPlaceResponse.from(meeting.getPlace()), MeetingHostResponse.from(meeting.getHost()),
				meeting.getMeetAt(), meeting.getCapacity(), meeting.getApprovedCount(), meeting.getJoinType(),
				meeting.getGenderCondition(), meeting.getAgeBands(), meeting.getCancelDeadlineAt(),
				meeting.getCheckinStartAt(), meeting.getCheckinEndAt(), meeting.getStatus(), detail.applicationClosed(),
				meeting.getKakaoMapUrl());
	}

}
