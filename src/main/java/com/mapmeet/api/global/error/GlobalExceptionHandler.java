package com.mapmeet.api.global.error;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/** 예외를 ErrorResponse 형식으로 바꾼다 */
@RestControllerAdvice
public class GlobalExceptionHandler {

	@ExceptionHandler(ApiException.class)
	ResponseEntity<ErrorResponse> handleApiException(ApiException ex) {
		return respond(ErrorResponse.of(ex.errorCode()), ex.errorCode());
	}

	/** @Valid 요청 본문 검사 실패. 어느 필드가 왜 틀렸는지 함께 알린다 */
	@ExceptionHandler(MethodArgumentNotValidException.class)
	ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException ex) {
		List<FieldErrorResponse> fieldErrors = ex.getBindingResult()
			.getFieldErrors()
			.stream()
			.map((error) -> new FieldErrorResponse(error.getField(), error.getDefaultMessage()))
			.toList();

		return respond(ErrorResponse.of(ErrorCode.VALIDATION_FAILED, fieldErrors), ErrorCode.VALIDATION_FAILED);
	}

	/**
	 * 쿼리 파라미터 같은 메서드 인자 검사 실패 (예: page·size의 @Min·@Max). 필드 이름은 파라미터 이름으로 알린다
	 */
	@ExceptionHandler(HandlerMethodValidationException.class)
	ResponseEntity<ErrorResponse> handleMethodValidation(HandlerMethodValidationException ex) {
		List<FieldErrorResponse> fieldErrors = ex.getParameterValidationResults()
			.stream()
			.flatMap((result) -> result.getResolvableErrors()
				.stream()
				.map((error) -> new FieldErrorResponse(result.getMethodParameter().getParameterName(),
						error.getDefaultMessage())))
			.toList();

		return respond(ErrorResponse.of(ErrorCode.VALIDATION_FAILED, fieldErrors), ErrorCode.VALIDATION_FAILED);
	}

	/** JSON 문법 오류, 타입이 맞지 않는 값 등 본문을 읽을 수 없는 요청 */
	@ExceptionHandler(HttpMessageNotReadableException.class)
	ResponseEntity<ErrorResponse> handleUnreadable(HttpMessageNotReadableException ex) {
		return respond(ErrorResponse.of(ErrorCode.INVALID_REQUEST), ErrorCode.INVALID_REQUEST);
	}

	/** 쿼리 파라미터를 원하는 타입으로 바꿀 수 없는 요청 (예: page=abc) */
	@ExceptionHandler(MethodArgumentTypeMismatchException.class)
	ResponseEntity<ErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
		return respond(ErrorResponse.of(ErrorCode.INVALID_REQUEST), ErrorCode.INVALID_REQUEST);
	}

	private static ResponseEntity<ErrorResponse> respond(ErrorResponse body, ErrorCode errorCode) {
		return ResponseEntity.status(errorCode.status()).body(body);
	}

}
