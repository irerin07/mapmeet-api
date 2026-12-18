package com.mapmeet.api.global.error;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

/** 오류 응답의 error 안쪽. 입력값 오류일 때만 fieldErrors가 붙는다 */
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public record ErrorDetail(String code, String message, List<FieldErrorResponse> fieldErrors) {
}
