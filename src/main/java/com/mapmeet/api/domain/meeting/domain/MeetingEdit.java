package com.mapmeet.api.domain.meeting.domain;

import com.mapmeet.api.domain.category.domain.Category;
import com.mapmeet.api.domain.place.domain.Place;

/** 모임 수정 내용. 바꾸지 않는 항목도 지금 값으로 채운다. 정원이 null이면 제한 없음 */
public record MeetingEdit(Place place, Category category, String title, String description, MeetingSchedule schedule,
		Integer capacity, JoinType joinType, ParticipationCondition condition, String kakaoMapUrl) {

}
