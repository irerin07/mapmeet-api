package com.mapmeet.api.domain.member.repository;

import java.util.Optional;

import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.global.common.ShortLockWait;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;

class MemberLockRepositoryImpl implements MemberLockRepository {

	@PersistenceContext
	private EntityManager em;

	@Override
	public Optional<Member> findByIdForUpdate(Long id) {
		return ShortLockWait.run(this.em,
				() -> Optional.ofNullable(this.em.find(Member.class, id, LockModeType.PESSIMISTIC_WRITE)));
	}

	@Override
	public Optional<Member> findByIdForShare(Long id) {
		return ShortLockWait.run(this.em,
				() -> Optional.ofNullable(this.em.find(Member.class, id, LockModeType.PESSIMISTIC_READ)));
	}

	@Override
	public void refreshForUpdate(Member member) {
		refresh(member, LockModeType.PESSIMISTIC_WRITE);
	}

	@Override
	public void refreshForShare(Member member) {
		refresh(member, LockModeType.PESSIMISTIC_READ);
	}

	private void refresh(Member member, LockModeType lockMode) {
		ShortLockWait.run(this.em, () -> {
			this.em.refresh(member, lockMode);

			return member;
		});
	}

}
