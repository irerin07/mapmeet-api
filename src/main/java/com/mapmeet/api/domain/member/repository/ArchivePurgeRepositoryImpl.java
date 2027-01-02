package com.mapmeet.api.domain.member.repository;

import com.mapmeet.api.global.common.ShortLockWait;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

class ArchivePurgeRepositoryImpl implements ArchivePurgeRepository {

	@PersistenceContext
	private EntityManager em;

	@Override
	public int deleteArchive(long memberId) {
		return ShortLockWait.run(this.em,
				() -> this.em.createQuery("delete from WithdrawnMemberArchive a where a.memberId = :memberId")
					.setParameter("memberId", memberId)
					.executeUpdate());
	}

}
