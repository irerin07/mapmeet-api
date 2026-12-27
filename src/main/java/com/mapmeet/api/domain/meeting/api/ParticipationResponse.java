package com.mapmeet.api.domain.meeting.api;

import com.mapmeet.api.domain.meeting.domain.Participation;
import com.mapmeet.api.domain.meeting.domain.ParticipationStatus;

/** 참가 신청 결과. 승인제 모임이면 REQUESTED(승인 대기), 바로 입장 모임이면 APPROVED */
public record ParticipationResponse(Long participationId, ParticipationStatus status) {

	static ParticipationResponse from(Participation participation) {
		return new ParticipationResponse(participation.getId(), participation.getStatus());
	}

}
