package com.mapmeet.api.domain.sanction.application;

import java.time.LocalDateTime;

import com.mapmeet.api.domain.meeting.application.CreateRestrictionRecorder;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.domain.sanction.domain.Sanction;
import com.mapmeet.api.domain.sanction.repository.SanctionRepository;
import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Component;

/** 내려진 제재를 기록으로 남긴다. 실제로 막는 종료 시각은 회원이 가지고 있다 */
@Component
@RequiredArgsConstructor
class SanctionRecorder implements CreateRestrictionRecorder {

	private final SanctionRepository sanctionRepository;

	@Override
	public void recordCreateRestriction(Member host, LocalDateTime startsAt, LocalDateTime endsAt) {
		this.sanctionRepository.save(Sanction.createRestriction(host, startsAt, endsAt));
	}

}
