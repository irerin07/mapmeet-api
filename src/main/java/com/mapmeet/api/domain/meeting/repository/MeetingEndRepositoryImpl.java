package com.mapmeet.api.domain.meeting.repository;

import java.time.LocalDateTime;

import com.mapmeet.api.global.common.ShortLockWait;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

class MeetingEndRepositoryImpl implements MeetingEndRepository {

	@PersistenceContext
	private EntityManager em;

	/** JPQL은 {@code @UpdateTimestamp}를 채우지 않아 수정 시각도 함께 넣는다 */
	@Override
	public int endActive(long id, LocalDateTime now) {
		return ShortLockWait.run(this.em, () -> this.em.createQuery("""
				update Meeting m set m.status = MeetingStatus.ENDED, m.endedAt = :now, m.updatedAt = :now
				where m.id = :id and m.status in (MeetingStatus.RECRUITING, MeetingStatus.FULL)
				""").setParameter("id", id).setParameter("now", now).executeUpdate());
	}

}
