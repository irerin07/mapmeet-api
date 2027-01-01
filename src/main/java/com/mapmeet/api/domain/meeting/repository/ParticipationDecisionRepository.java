package com.mapmeet.api.domain.meeting.repository;

import java.time.LocalDateTime;

import com.mapmeet.api.domain.meeting.domain.OverdueApplication;

/**
 * 승인 대기 신청의 상태를 조건부 UPDATE 하나로 바꾼다. 먼저 바꾼 쪽만 1을 돌려받으므로, 회원이나 모임을 잠가 한 줄로 세우지 않아도 된다. 이미
 * 읽어 둔 참가 엔티티의 값은 바뀌지 않는다.
 * <p>
 * 다른 요청이 같은 행을 바꾸는 중이면 3초까지만 기다린다. 넘으면 {@code PessimisticLockingFailureException}이 난다.
 */
public interface ParticipationDecisionRepository {

	/** 승인 대기 신청을 승인한다. 이미 결정·취소됐으면 0. 모임의 승인 인원은 부르는 쪽이 함께 올린다 */
	int approvePending(long participationId, LocalDateTime now);

	/** 방장이 승인 대기 신청을 거절한다. 이미 결정·취소됐으면 0 */
	int rejectPending(long participationId, LocalDateTime now);

	/** 모임이 취소돼 승인 대기 신청을 자동 거절한다. 방장이 거절한 것이 아니라고 표시를 남긴다. 이미 결정·취소됐으면 0 */
	int rejectPendingAutomatically(long participationId, LocalDateTime now);

	/** 신청자가 승인 대기 신청을 취소한다. 이미 결정·취소됐으면 0. 승인된 참가는 자리도 비워야 하므로 바꾸지 않는다 */
	int cancelPending(long participationId, LocalDateTime now);

	/**
	 * 신청 마감이 지난 승인 대기 신청을 자동 거절한다. 방장의 거절과 달리 다시 신청할 수 있게 표시를 남긴다. 그사이 신청이 결정·취소됐거나 마감이
	 * 미뤄졌으면 0
	 */
	int rejectOverdue(OverdueApplication application, LocalDateTime now);

}
