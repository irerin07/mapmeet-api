package com.mapmeet.api.global.error;

/** 규칙 위반을 알리는 예외. GlobalExceptionHandler가 ErrorCode의 상태와 메시지로 응답한다 */
public class ApiException extends RuntimeException {

	private final ErrorCode errorCode;

	public ApiException(ErrorCode errorCode) {
		super(errorCode.message());
		this.errorCode = errorCode;
	}

	public ErrorCode errorCode() {
		return this.errorCode;
	}

}
