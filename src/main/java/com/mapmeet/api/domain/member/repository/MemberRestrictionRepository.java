package com.mapmeet.api.domain.member.repository;

import java.time.LocalDateTime;

/** 회원에게 거는 제한 */
public interface MemberRestrictionRepository {

	/**
	 * 모임 개설 제한(7일 제한, 24시간 개설 금지)의 종료 시각을 쓴다. 이미 더 늦은 제한이 있으면 그대로 두고 0을 돌려준다. 회원을 읽어서 고치지
	 * 않고 이 칸만 바꾸므로, 그사이 다른 요청이 바꾼 값(정지, 비밀번호)을 덮어쓰지 않는다. 회원 행을 3초 넘게 기다리면
	 * {@code PessimisticLockingFailureException}이 난다
	 */
	int restrictCreateUntil(long id, LocalDateTime until, LocalDateTime now);

}
