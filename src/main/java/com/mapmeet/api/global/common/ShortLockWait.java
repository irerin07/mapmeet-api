package com.mapmeet.api.global.common;

import java.util.function.Supplier;

import jakarta.persistence.EntityManager;

/**
 * 행 잠금을 3초까지만 기다리게 한다. 넘으면 리포지토리 밖에서 {@code PessimisticLockingFailureException}이 난다. 오래
 * 기다리는 요청이 DB 연결을 쥐고 있어 다른 요청까지 막지 않게 하려는 것이다.
 * <p>
 * MySQL은 쿼리 하나에 잠금 대기 시간을 줄 수 없다 (Hibernate의 lock.timeout 힌트는 무시되고, SET_VAR 힌트도 이 변수를 받지
 * 않는다). 그래서 잠금 조회 직전에만 이 연결의 innodb_lock_wait_timeout을 줄이고, 잠금을 얻거나 실패한 직후 기본값으로 되돌린다.
 * 연결은 풀로 돌아가 다른 요청이 쓰므로 되돌리기를 빠뜨리면 안 된다.
 */
public final class ShortLockWait {

	private static final int LOCK_WAIT_SECONDS = 3;

	private ShortLockWait() {
	}

	public static <T> T run(EntityManager em, Supplier<T> lockingRead) {
		em.createNativeQuery("set session innodb_lock_wait_timeout = " + LOCK_WAIT_SECONDS).executeUpdate();
		try {
			return lockingRead.get();
		}
		finally {
			em.createNativeQuery("set session innodb_lock_wait_timeout = default").executeUpdate();
		}
	}

}
