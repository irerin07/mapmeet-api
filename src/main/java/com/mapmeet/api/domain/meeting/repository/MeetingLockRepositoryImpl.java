package com.mapmeet.api.domain.meeting.repository;

import java.util.Optional;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.global.common.ShortLockWait;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;

class MeetingLockRepositoryImpl implements MeetingLockRepository {

	@PersistenceContext
	private EntityManager em;

	@Override
	public Optional<Meeting> findByIdForUpdate(long id) {
		return ShortLockWait.run(this.em,
				() -> Optional.ofNullable(this.em.find(Meeting.class, id, LockModeType.PESSIMISTIC_WRITE)));
	}

	@Override
	public Optional<Meeting> findByIdForShare(long id) {
		return ShortLockWait.run(this.em,
				() -> Optional.ofNullable(this.em.find(Meeting.class, id, LockModeType.PESSIMISTIC_READ)));
	}

}
