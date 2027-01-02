package com.mapmeet.api.domain.member.application;

import java.time.Clock;
import java.time.LocalDateTime;

import com.mapmeet.api.domain.member.domain.RejoinRestriction;
import com.mapmeet.api.domain.member.repository.RejoinRestrictionRepository;
import com.mapmeet.api.global.error.LockFailure;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionOperations;

/** 끝난 재가입 제한을 지운다. 더 막지 않는 사람의 CI 해시를 남겨 두지 않는다. 여러 번 돌아도 결과가 같다 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EndedRejoinRestrictionCleanupService {

	private final Clock clock;

	private final RejoinRestrictionRepository rejoinRestrictionRepository;

	private final TransactionOperations transactionOperations;

	/** 지운 제한 수를 돌려준다. 한 건씩 커밋해, 하나가 실패해도 나머지는 지우고 지운 자리의 잠금을 오래 쥐지 않는다 */
	public int deleteEnded() {
		LocalDateTime now = LocalDateTime.now(this.clock);

		return this.rejoinRestrictionRepository.findEnded(now).stream().mapToInt((ended) -> delete(ended, now)).sum();
	}

	/** 실패한 제한은 다음 실행에서 다시 찾는다. 다시 해도 풀리지 않을 실패는 살펴보도록 error로 남긴다. CI 해시는 로그에 남기지 않는다 */
	private int delete(RejoinRestriction ended, LocalDateTime now) {
		try {
			return this.transactionOperations
				.execute((status) -> this.rejoinRestrictionRepository.deleteEnded(ended.getCiHash(), now));
		}
		catch (RuntimeException ex) {
			if (LockFailure.isCauseOf(ex)) {
				log.warn("끝난 재가입 제한 {}을(를) 지우지 못해 다음 실행으로 미룹니다", ended.getId(), ex);
			}
			else {
				log.error("끝난 재가입 제한 {}을(를) 지우지 못했습니다. 다시 해도 풀리지 않을 수 있습니다", ended.getId(), ex);
			}

			return 0;
		}
	}

}
