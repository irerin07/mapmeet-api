package com.mapmeet.api.domain.meeting.api;

import java.time.LocalDateTime;
import java.util.Set;

import com.mapmeet.api.domain.meeting.domain.AgeBand;
import com.mapmeet.api.domain.meeting.domain.GenderCondition;
import com.mapmeet.api.domain.meeting.domain.JoinType;

/** 입력 검사를 모두 통과하는 모임 개설 요청. 테스트마다 필요한 칸만 바꾼 뒤 build() 한다 */
class MeetingCreateRequestDraft {

	Long placeId = 1L;

	Long categoryId = 1L;

	String title = "저녁 모임";

	String description = "같이 저녁 먹어요";

	LocalDateTime meetAt = LocalDateTime.of(2027, 1, 10, 19, 0);

	Integer capacity = 4;

	JoinType joinType = JoinType.APPROVAL;

	GenderCondition genderCondition = GenderCondition.ANY;

	Set<AgeBand> ageBands = Set.of();

	Integer deadlineHoursBefore = 2;

	Integer checkinStartMinutesBefore = 20;

	Integer checkinEndMinutesAfter = 40;

	String kakaoMapUrl = null;

	MeetingCreateRequest build() {
		return new MeetingCreateRequest(this.placeId, this.categoryId, this.title, this.description, this.meetAt,
				this.capacity, this.joinType, this.genderCondition, this.ageBands, this.deadlineHoursBefore,
				this.checkinStartMinutesBefore, this.checkinEndMinutesAfter, this.kakaoMapUrl);
	}

}
