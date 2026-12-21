package com.mapmeet.api.domain.member.repository;

import java.util.Optional;

import com.mapmeet.api.domain.member.domain.Member;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;

/**
 * MySQL은 쿼리 하나에 잠금 대기 시간을 줄 수 없다 (Hibernate의 lock.timeout 힌트는 무시되고, SET_VAR 힌트도 이 변수를 받지
 * 않는다). 그래서 잠금 조회 직전에만 이 연결의 innodb_lock_wait_timeout을 줄이고, 잠금을 얻거나 실패한 직후 기본값으로 되돌린다.
 * 연결은 풀로 돌아가 다른 요청이 쓰므로 되돌리기를 빠뜨리면 안 된다.
 */
class MemberLockRepositoryImpl implements MemberLockRepository {

	private static final int LOCK_WAIT_SECONDS = 3;

	@PersistenceContext
	private EntityManager em;

	@Override
	public Optional<Member> findByIdForUpdate(Long id) {
		this.em.createNativeQuery("set session innodb_lock_wait_timeout = " + LOCK_WAIT_SECONDS).executeUpdate();
		try {
			return Optional.ofNullable(this.em.find(Member.class, id, LockModeType.PESSIMISTIC_WRITE));
		}
		finally {
			this.em.createNativeQuery("set session innodb_lock_wait_timeout = default").executeUpdate();
		}
	}

}
