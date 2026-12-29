package com.mapmeet.api.domain.meeting.repository;

import java.time.LocalDateTime;

import com.mapmeet.api.domain.meeting.domain.OverdueApplication;
import com.mapmeet.api.global.common.ShortLockWait;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

class ParticipationDecisionRepositoryImpl implements ParticipationDecisionRepository {

	@PersistenceContext
	private EntityManager em;

	/**
	 * MySQL은 UPDATE가 함께 읽은 모임 행도 공유 잠금으로 잡아, 방장이 마감을 미루는 중이면 끝나길 기다렸다가 새 마감으로 판단한다. 모임 →
	 * 참가 순으로 읽어야 모임을 잠근 뒤 참가를 바꾸는 승인·취소와 서로 기다리지 않으므로, STRAIGHT_JOIN으로 순서를 못박는다 (JPQL에는
	 * 없다)
	 */
	@Override
	public int rejectOverdue(OverdueApplication application, LocalDateTime now) {
		return ShortLockWait.run(this.em,
				() -> this.em.createNativeQuery("""
						update meeting m straight_join participation p on p.meeting_id = m.id
						set p.status = 'REJECTED', p.auto_rejected = true, p.decided_at = :now
						where m.id = :meetingId and m.cancel_deadline_at <= :now
						  and p.id = :participationId and p.status = 'REQUESTED'
						""")
					.setParameter("now", now)
					.setParameter("meetingId", application.meetingId())
					.setParameter("participationId", application.participationId())
					.executeUpdate());
	}

}
