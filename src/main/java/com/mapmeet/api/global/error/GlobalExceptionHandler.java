package com.mapmeet.api.global.error;

import java.sql.SQLTransientConnectionException;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

import lombok.extern.slf4j.Slf4j;
import org.apache.tomcat.util.http.InvalidParameterException;

import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.firewall.RequestRejectedException;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.validation.FieldError;
import org.springframework.validation.method.ParameterErrors;
import org.springframework.validation.method.ParameterValidationResult;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * 예외를 ErrorResponse 형식으로 바꾼다. Spring Security의 401·403과 방화벽 거절도 SecurityErrorHandler를 거쳐
 * 여기로 온다
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

	@ExceptionHandler(ApiException.class)
	ResponseEntity<ErrorResponse> handleApiException(ApiException ex) {
		return respond(ErrorResponse.of(ex.errorCode()), ex.errorCode());
	}

	/**
	 * @Valid 요청 객체 검사 실패. 어느 필드가 왜 틀렸는지 함께 알린다. 쿼리 파라미터를 필드 타입으로 바꾸지 못한 경우(예: swLat=abc)는
	 * 규칙 위반이 아니라 읽을 수 없는 요청이다
	 */
	@ExceptionHandler(MethodArgumentNotValidException.class)
	ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException ex) {
		if (ex.getBindingResult().getFieldErrors().stream().anyMatch(FieldError::isBindingFailure)) {
			return respond(ErrorResponse.of(ErrorCode.INVALID_REQUEST), ErrorCode.INVALID_REQUEST);
		}

		List<FieldErrorResponse> fieldErrors = ex.getBindingResult()
			.getFieldErrors()
			.stream()
			.map((error) -> new FieldErrorResponse(error.getField(), error.getDefaultMessage()))
			.toList();

		return respond(ErrorResponse.of(ErrorCode.VALIDATION_FAILED, fieldErrors), ErrorCode.VALIDATION_FAILED);
	}

	/**
	 * 쿼리 파라미터 같은 메서드 인자 검사 실패 (예: page·size의 @Min·@Max). 이런 인자가 있는 메서드는 함께 받는 @Valid 요청
	 * 객체의 검사 실패도 여기로 온다
	 */
	@ExceptionHandler(HandlerMethodValidationException.class)
	ResponseEntity<ErrorResponse> handleMethodValidation(HandlerMethodValidationException ex) {
		List<FieldErrorResponse> fieldErrors = ex.getParameterValidationResults()
			.stream()
			.flatMap(GlobalExceptionHandler::fieldErrorsOf)
			.toList();

		return respond(ErrorResponse.of(ErrorCode.VALIDATION_FAILED, fieldErrors), ErrorCode.VALIDATION_FAILED);
	}

	/** 요청 객체면 그 안의 필드 이름으로, 파라미터 하나면 파라미터 이름으로 알린다 */
	private static Stream<FieldErrorResponse> fieldErrorsOf(ParameterValidationResult result) {
		if (result instanceof ParameterErrors errors) {
			return errors.getFieldErrors()
				.stream()
				.map((error) -> new FieldErrorResponse(error.getField(), error.getDefaultMessage()));
		}

		return result.getResolvableErrors()
			.stream()
			.map((error) -> new FieldErrorResponse(result.getMethodParameter().getParameterName(),
					error.getDefaultMessage()));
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

	/** 톰캣이 읽을 수 없는 파라미터 (예: UTF-8이 아닌 방식으로 인코딩한 글자) */
	@ExceptionHandler(InvalidParameterException.class)
	ResponseEntity<ErrorResponse> handleInvalidParameter(InvalidParameterException ex) {
		return respond(ErrorResponse.of(ErrorCode.INVALID_REQUEST), ErrorCode.INVALID_REQUEST);
	}

	/** Spring Security 방화벽이 위험하다고 본 요청 (예: 주소의 //, ;) */
	@ExceptionHandler(RequestRejectedException.class)
	ResponseEntity<ErrorResponse> handleRequestRejected(RequestRejectedException ex) {
		return respond(ErrorResponse.of(ErrorCode.INVALID_REQUEST), ErrorCode.INVALID_REQUEST);
	}

	/** 토큰이 없거나 잘못된 요청 */
	@ExceptionHandler(AuthenticationException.class)
	ResponseEntity<ErrorResponse> handleAuthentication(AuthenticationException ex) {
		return respond(ErrorResponse.of(ErrorCode.UNAUTHORIZED), ErrorCode.UNAUTHORIZED);
	}

	/** 로그인했지만 권한이 없는 요청 */
	@ExceptionHandler(AccessDeniedException.class)
	ResponseEntity<ErrorResponse> handleAccessDenied(AccessDeniedException ex) {
		return respond(ErrorResponse.of(ErrorCode.ACCESS_DENIED), ErrorCode.ACCESS_DENIED);
	}

	/** 없는 주소 */
	@ExceptionHandler(NoResourceFoundException.class)
	ResponseEntity<ErrorResponse> handleNotFound(NoResourceFoundException ex) {
		return respond(ErrorResponse.of(ErrorCode.NOT_FOUND), ErrorCode.NOT_FOUND);
	}

	/** 주소는 있지만 그 HTTP 메서드는 받지 않는다 */
	@ExceptionHandler(HttpRequestMethodNotSupportedException.class)
	ResponseEntity<ErrorResponse> handleMethodNotAllowed(HttpRequestMethodNotSupportedException ex) {
		return respond(ErrorResponse.of(ErrorCode.METHOD_NOT_ALLOWED), ErrorCode.METHOD_NOT_ALLOWED);
	}

	/** JSON이 아닌 본문 형식 */
	@ExceptionHandler(HttpMediaTypeNotSupportedException.class)
	ResponseEntity<ErrorResponse> handleUnsupportedMediaType(HttpMediaTypeNotSupportedException ex) {
		return respond(ErrorResponse.of(ErrorCode.UNSUPPORTED_MEDIA_TYPE), ErrorCode.UNSUPPORTED_MEDIA_TYPE);
	}

	/**
	 * 다른 요청과 잠금이 얽혀 DB가 되돌린 요청 (교착, 대기 시간 초과). 저장된 것이 없으므로 그대로 다시 보내면 된다.
	 * MemberLock·MeetingLock의 3초 대기는 거기서 먼저 바꾼다. 여기에는 조건부 UPDATE의 대기 초과와 교착이 온다. 교착이면 잠금
	 * 순서를 살펴봐야 하므로 로그에 남긴다
	 */
	@ExceptionHandler(PessimisticLockingFailureException.class)
	ResponseEntity<ErrorResponse> handleLockFailure(PessimisticLockingFailureException ex) {
		log.warn("잠금 실패로 되돌린 요청", ex);

		return respond(ErrorResponse.of(ErrorCode.REQUEST_IN_PROGRESS), ErrorCode.REQUEST_IN_PROGRESS);
	}

	/**
	 * DB 연결을 제때 얻지 못한 요청. 요청이 몰려 연결이 모자라거나 DB에 접속할 수 없을 때다. 트랜잭션을 시작하다 실패하면
	 * CannotCreateTransactionException, 트랜잭션 밖에서 조회하다 실패하면(로그인의 회원 조회 등)
	 * DataAccessResourceFailureException이 온다
	 */
	@ExceptionHandler({ CannotCreateTransactionException.class, DataAccessResourceFailureException.class })
	ResponseEntity<ErrorResponse> handleConnectionShortage(RuntimeException ex) {
		// 쿼리 도중 끊긴 연결도 같은 예외로 온다. 이미 저장됐을 수 있어 그대로 다시 보내라고 하지 않는다
		if (ex instanceof DataAccessResourceFailureException && !isConnectionWaitTimeout(ex)) {
			return handleUnexpected(ex);
		}

		log.warn("DB 연결을 얻지 못한 요청", ex);

		return respond(ErrorResponse.of(ErrorCode.SERVER_BUSY), ErrorCode.SERVER_BUSY);
	}

	/** HikariCP는 기다리는 한도를 넘기면 SQLTransientConnectionException을 던진다 */
	private static boolean isConnectionWaitTimeout(Throwable ex) {
		return Stream.iterate(ex, Objects::nonNull, Throwable::getCause)
			.anyMatch(SQLTransientConnectionException.class::isInstance);
	}

	/** 예상 못 한 오류. 내부 메시지는 로그에만 남기고 응답에는 드러내지 않는다 */
	@ExceptionHandler(Exception.class)
	ResponseEntity<ErrorResponse> handleUnexpected(Exception ex) {
		log.error("처리하지 못한 예외", ex);

		return respond(ErrorResponse.of(ErrorCode.INTERNAL_ERROR), ErrorCode.INTERNAL_ERROR);
	}

	private static ResponseEntity<ErrorResponse> respond(ErrorResponse body, ErrorCode errorCode) {
		return ResponseEntity.status(errorCode.status()).body(body);
	}

}
