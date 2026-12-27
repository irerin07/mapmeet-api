package com.mapmeet.api.domain.meeting.domain;

import java.time.LocalDateTime;
import java.util.Set;

import com.mapmeet.api.domain.category.domain.Category;
import com.mapmeet.api.domain.place.domain.Place;

/** 지금 모임과 똑같은 수정 내용 (신청 마감 2시간 전, 체크인 -20분 ~ +40분). 테스트마다 필요한 칸만 바꾼 뒤 build() 한다 */
class MeetingEditDraft {

	Place place;

	Category category;

	String title;

	String description;

	LocalDateTime meetAt;

	int deadlineHoursBefore = 2;

	int checkinStartMinutesBefore = 20;

	int checkinEndMinutesAfter = 40;

	Integer capacity;

	JoinType joinType;

	GenderCondition genderCondition;

	Set<AgeBand> ageBands;

	String kakaoMapUrl;

	MeetingEditDraft(Meeting meeting) {
		this.place = meeting.getPlace();
		this.category = meeting.getCategory();
		this.title = meeting.getTitle();
		this.description = meeting.getDescription();
		this.meetAt = meeting.getMeetAt();
		this.capacity = meeting.getCapacity();
		this.joinType = meeting.getJoinType();
		this.genderCondition = meeting.getGenderCondition();
		this.ageBands = meeting.getAgeBands();
		this.kakaoMapUrl = meeting.getKakaoMapUrl();
	}

	MeetingEdit build() {
		return new MeetingEdit(this.place, this.category, this.title, this.description,
				MeetingSchedule.of(this.meetAt, this.deadlineHoursBefore, this.checkinStartMinutesBefore,
						this.checkinEndMinutesAfter),
				this.capacity, this.joinType, new ParticipationCondition(this.genderCondition, this.ageBands),
				this.kakaoMapUrl);
	}

}
