package com.mapmeet.api.global.error;

import org.springframework.dao.PessimisticLockingFailureException;

/** 다른 요청과 잠금이 얽혀 난 실패인지 가린다. 앞 요청이 끝나면 풀리므로, 주기 작업은 이런 실패만 다음 실행으로 미룬다 */
public final class LockFailure {

	private LockFailure() {
	}

	/** 저장하다 난 잠금 실패(교착, 대기 초과)와, 회원·모임을 잠그다 난 실패를 바꾼 {@code REQUEST_IN_PROGRESS} */
	public static boolean isCauseOf(RuntimeException ex) {
		if (ex instanceof ApiException apiException) {
			return apiException.errorCode() == ErrorCode.REQUEST_IN_PROGRESS;
		}

		return ex instanceof PessimisticLockingFailureException;
	}

}
