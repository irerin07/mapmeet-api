package com.mapmeet.api.global.error;

/** 입력값 오류 한 건. 어느 필드가 왜 틀렸는지 */
public record FieldErrorResponse(String field, String message) {
}
