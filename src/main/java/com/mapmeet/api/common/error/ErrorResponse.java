package com.mapmeet.api.common.error;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

/** 모든 API 오류 응답의 모양. 입력값 오류일 때만 fieldErrors가 붙는다 */
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public record ErrorResponse(String code, String message, List<FieldError> fieldErrors) {

	public static ErrorResponse of(ErrorCode errorCode) {
		return of(errorCode, List.of());
	}

	public static ErrorResponse of(ErrorCode errorCode, List<FieldError> fieldErrors) {
		return new ErrorResponse(errorCode.name(), errorCode.message(), fieldErrors);
	}

	public record FieldError(String field, String message) {
	}

}
