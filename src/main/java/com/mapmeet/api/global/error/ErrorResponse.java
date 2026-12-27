package com.mapmeet.api.global.error;

import java.util.List;

/** 모든 API 오류 응답의 모양. {"error": {"code", "message", "fieldErrors"}} */
public record ErrorResponse(ErrorDetail error) {

	public static ErrorResponse of(ErrorCode errorCode) {
		return of(errorCode, List.of());
	}

	public static ErrorResponse of(ErrorCode errorCode, List<FieldErrorResponse> fieldErrors) {
		return new ErrorResponse(new ErrorDetail(errorCode.name(), errorCode.message(), fieldErrors));
	}

}
