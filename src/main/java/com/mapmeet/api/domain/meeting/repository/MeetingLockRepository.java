package com.mapmeet.api.domain.meeting.repository;

import java.util.Optional;

import com.mapmeet.api.domain.meeting.domain.Meeting;

/** 모임 행 잠금. 서비스는 직접 쓰지 않고 {@code MeetingLock}을 거친다 */
public interface MeetingLockRepository {

	/**
	 * 모임 행을 잠그고 가장 최근에 커밋된 값을 읽는다 (SELECT ... FOR UPDATE). 엔티티를 고치면 모든 컬럼을 저장하므로, 잠그지 않으면
	 * 그 사이 승인으로 올라간 승인 인원을 옛 값으로 덮어쓴다.
	 * <p>
	 * 잠금은 3초까지만 기다린다. 넘으면 {@code PessimisticLockingFailureException}이 난다.
	 */
	Optional<Meeting> findByIdForUpdate(long id);

	/**
	 * 다른 요청이 바꾸지 못하게만 잠그고 읽는다 (SELECT ... FOR SHARE). 이렇게 읽는 요청끼리는 기다리지 않는다. 대기 한도는 위와 같다
	 */
	Optional<Meeting> findByIdForShare(long id);

}
