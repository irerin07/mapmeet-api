package com.mapmeet.api.domain.meeting.application;

import java.time.Clock;
import java.time.LocalDateTime;

import com.mapmeet.api.domain.meeting.repository.CancelRequestRepository;
import com.mapmeet.api.global.error.LockFailure;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionOperations;

/** 시간이 다 된 취소 요청의 결과를 낸다. 여러 번 돌거나 두 서버에서 함께 돌아도 결과가 같다 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CancelRequestExpiryService {

	private final Clock clock;

	private final MeetingLock meetingLock;

	private final CancelRequestRepository cancelRequestRepository;

	private final CancelRequestSettler cancelRequestSettler;

	private final TransactionOperations transactionOperations;

	/** 하나가 실패해도 나머지는 끝낸다. 남은 요청은 다음 실행에서 다시 찾는다 */
	public void closeExpired() {
		LocalDateTime now = LocalDateTime.now(this.clock);

		for (long meetingId : this.cancelRequestRepository.findMeetingIdsOfExpired(now)) {
			try {
				close(meetingId);
			}
			catch (RuntimeException ex) {
				logFailure(meetingId, ex);
			}
		}
	}

	/**
	 * 주기 작업이 돌기 전에 참가자가 나가거나 방장이 다시 요청해도 결과가 달라지지 않게, 그 처리 앞에서 먼저 끝낸다. 따로 커밋하므로 다른 트랜잭션
	 * 안에서 부르지 않는다. 시간이 다 된 요청이 없으면 모임을 잠그지 않는다
	 */
	void closeExpiredOf(long meetingId, LocalDateTime now) {
		if (this.cancelRequestRepository.existsExpired(meetingId, now)) {
			close(meetingId);
		}
	}

	private void close(long meetingId) {
		this.transactionOperations.executeWithoutResult((status) -> {
			// 트랜잭션의 첫 DB 읽기여야 한다 (MeetingLock 참고). 이 앞에 조회를 넣지 않는다
			this.meetingLock.lock(meetingId);
			// 잠금이나 앞 모임들을 기다리는 사이 집합 시각이 됐을 수 있어 찾을 때의 시각이 아니라 지금 시각으로 본다
			this.cancelRequestSettler.settlePending(meetingId, LocalDateTime.now(this.clock));
		});
	}

	private static void logFailure(long meetingId, RuntimeException ex) {
		if (LockFailure.isCauseOf(ex)) {
			log.warn("모임 {}의 취소 요청을 끝내지 못해 다음 실행으로 미룹니다", meetingId, ex);
		}
		else {
			log.error("모임 {}의 취소 요청을 끝내지 못했습니다. 다시 해도 풀리지 않을 수 있습니다", meetingId, ex);
		}
	}

}
