package com.mapmeet.api.domain.member.repository;

import java.time.LocalDateTime;

import com.mapmeet.api.global.common.ShortLockWait;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

class MemberRestrictionRepositoryImpl implements MemberRestrictionRepository {

	@PersistenceContext
	private EntityManager em;

	/** JPQL은 {@code @UpdateTimestamp}를 채우지 않아 수정 시각도 함께 넣는다 */
	@Override
	public int restrictCreateUntil(long id, LocalDateTime until, LocalDateTime now) {
		return ShortLockWait.run(this.em, () -> this.em.createQuery("""
				update Member m set m.createRestrictedUntil = :until, m.updatedAt = :now
				where m.id = :id and (m.createRestrictedUntil is null or m.createRestrictedUntil < :until)
				""").setParameter("id", id).setParameter("until", until).setParameter("now", now).executeUpdate());
	}

}
