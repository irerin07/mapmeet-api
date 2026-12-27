package com.mapmeet.api.domain.sanction.application;

import com.mapmeet.api.domain.meeting.application.LateCancelRecorder;
import com.mapmeet.api.domain.meeting.domain.Participation;
import com.mapmeet.api.domain.sanction.domain.PenaltyEvent;
import com.mapmeet.api.domain.sanction.domain.PenaltyType;
import com.mapmeet.api.domain.sanction.repository.PenaltyEventRepository;
import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Component;

/** 위반을 원장에 남긴다. 제재 단계는 여기서 정하지 않는다 */
@Component
@RequiredArgsConstructor
class PenaltyRecorder implements LateCancelRecorder {

	private final PenaltyEventRepository penaltyEventRepository;

	@Override
	public void recordLateCancel(Participation participation) {
		this.penaltyEventRepository.save(new PenaltyEvent(participation.getMember(), PenaltyType.LATE_CANCEL,
				participation, participation.getCanceledAt()));
	}

}
