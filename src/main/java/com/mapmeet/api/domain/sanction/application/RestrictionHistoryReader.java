package com.mapmeet.api.domain.sanction.application;

import com.mapmeet.api.domain.member.application.RestrictionHistoryChecker;
import com.mapmeet.api.domain.sanction.repository.SanctionRepository;
import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Component;

/** 회원이 받은 제재 이력을 알려 준다 */
@Component
@RequiredArgsConstructor
class RestrictionHistoryReader implements RestrictionHistoryChecker {

	private final SanctionRepository sanctionRepository;

	@Override
	public boolean hasParticipationRestriction(long memberId) {
		return this.sanctionRepository.existsParticipationRestriction(memberId);
	}

}
