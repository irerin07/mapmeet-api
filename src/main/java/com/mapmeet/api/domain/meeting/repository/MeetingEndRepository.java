package com.mapmeet.api.domain.meeting.repository;

import java.time.LocalDateTime;

/** 모임 종료. 방장의 종료와 자동 종료가 겹쳐도 먼저 한 쪽만 되도록 조건부 UPDATE 하나로 바꾼다 */
public interface MeetingEndRepository {

	/**
	 * 모집중·마감인 모임을 종료한다. 이미 종료·취소됐거나 없는 모임이면 0이고, 앞서 남은 종료 시각을 바꾸지 않는다. 이미 읽어 둔 모임 엔티티의 값은
	 * 바뀌지 않는다.
	 * <p>
	 * 다른 요청이 모임을 바꾸는 중이면 3초까지만 기다린다. 넘으면 {@code PessimisticLockingFailureException}이 난다.
	 */
	int endActive(long id, LocalDateTime now);

}
