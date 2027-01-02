package com.mapmeet.api.domain.member.application;

import java.time.Clock;
import java.time.LocalDateTime;

import com.mapmeet.api.domain.member.repository.RejoinRestrictionRepository;
import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 끝난 재가입 제한을 지운다. 더 막지 않는 사람의 CI 해시를 남겨 두지 않는다. 여러 번 돌아도 결과가 같다 */
@Service
@RequiredArgsConstructor
public class EndedRejoinRestrictionCleanupService {

	private final Clock clock;

	private final RejoinRestrictionRepository rejoinRestrictionRepository;

	/** 지운 제한 수를 돌려준다 */
	@Transactional
	public int deleteEnded() {
		LocalDateTime now = LocalDateTime.now(this.clock);

		return this.rejoinRestrictionRepository.findEndedCiHashes(now)
			.stream()
			.mapToInt((ciHash) -> this.rejoinRestrictionRepository.deleteEnded(ciHash, now))
			.sum();
	}

}
