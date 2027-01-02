package com.mapmeet.api.global.error;

import org.springframework.http.HttpStatus;

/** API 오류 코드. 클라이언트는 code로 분기하고, message는 사용자에게 그대로 보여 줄 수 있는 문장이다 */
public enum ErrorCode {

	INVALID_REQUEST(HttpStatus.BAD_REQUEST, "요청 형식이 올바르지 않습니다."),
	VALIDATION_FAILED(HttpStatus.BAD_REQUEST, "입력값을 다시 확인해 주세요."), UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "로그인이 필요합니다."),
	ACCESS_DENIED(HttpStatus.FORBIDDEN, "권한이 없습니다."), NOT_FOUND(HttpStatus.NOT_FOUND, "요청한 주소를 찾을 수 없습니다."),
	METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "지원하지 않는 요청 방식입니다."),
	UNSUPPORTED_MEDIA_TYPE(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "지원하지 않는 본문 형식입니다."),
	INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "일시적인 오류가 발생했습니다. 잠시 후 다시 시도해 주세요."),
	SERVER_BUSY(HttpStatus.SERVICE_UNAVAILABLE, "지금 이용자가 많아 요청을 처리하지 못했습니다. 잠시 후 다시 시도해 주세요."),
	REQUIRED_AGREEMENT_MISSING(HttpStatus.BAD_REQUEST, "필수 약관에 모두 동의해 주세요."),
	PASSWORD_SAME_AS_EMAIL(HttpStatus.BAD_REQUEST, "비밀번호는 이메일과 다르게 정해 주세요."),
	PASSWORD_SAME_AS_CURRENT(HttpStatus.BAD_REQUEST, "지금 쓰는 비밀번호와 다른 비밀번호로 정해 주세요."),
	IDENTITY_VERIFICATION_NOT_FOUND(HttpStatus.BAD_REQUEST, "본인인증 정보를 찾을 수 없습니다. 본인인증을 다시 진행해 주세요."),
	IDENTITY_VERIFICATION_EXPIRED(HttpStatus.BAD_REQUEST, "본인인증 후 10분이 지났습니다. 본인인증을 다시 진행해 주세요."),
	UNDERAGE(HttpStatus.FORBIDDEN, "만 19세 이상만 가입할 수 있습니다."),
	REJOIN_RESTRICTED(HttpStatus.FORBIDDEN, "탈퇴 전 이용 제한 이력이 있어 일정 기간 다시 가입할 수 없습니다."),
	ALREADY_REGISTERED(HttpStatus.CONFLICT, "이미 가입한 회원입니다. 가입한 이메일로 로그인해 주세요."),
	DUPLICATE_EMAIL(HttpStatus.CONFLICT, "이미 사용 중인 이메일입니다."),
	DUPLICATE_NICKNAME(HttpStatus.CONFLICT, "이미 사용 중인 닉네임입니다."),
	INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "이메일 또는 비밀번호가 맞지 않습니다."),
	BANNED_MEMBER(HttpStatus.FORBIDDEN, "이용이 영구 정지된 계정입니다."),
	INVALID_REFRESH_TOKEN(HttpStatus.UNAUTHORIZED, "로그인이 만료되었습니다. 다시 로그인해 주세요."),
	MEMBER_NOT_FOUND(HttpStatus.NOT_FOUND, "본인인증한 정보로 가입한 회원이 없습니다."),

	// 탈퇴
	WRONG_PASSWORD(HttpStatus.BAD_REQUEST, "비밀번호가 맞지 않습니다."),
	WITHDRAW_ACTIVE_MEETING(HttpStatus.CONFLICT,
			"아직 끝나지 않은 모임이 있어 탈퇴할 수 없습니다. 연 모임이나 참가·신청을 정리하거나 모임이 끝난 뒤 다시 시도해 주세요."),

	PLACE_NOT_FOUND(HttpStatus.NOT_FOUND, "장소를 찾을 수 없습니다. 장소를 다시 골라 주세요."),
	CATEGORY_NOT_FOUND(HttpStatus.NOT_FOUND, "카테고리를 찾을 수 없습니다. 카테고리를 다시 골라 주세요."),
	APPLICATION_DEADLINE_PASSED(HttpStatus.BAD_REQUEST, "신청 마감 시각이 이미 지났습니다. 집합 시간이나 신청 마감을 다시 정해 주세요."),
	MEET_AT_TOO_FAR(HttpStatus.BAD_REQUEST, "모임은 오늘부터 2개월 뒤 날짜까지 열 수 있습니다."),
	HOST_NOT_ELIGIBLE(HttpStatus.BAD_REQUEST, "방장도 모임의 성별·연령대 조건에 맞아야 합니다. 참가 조건을 다시 정해 주세요."),
	MEMBER_RESTRICTED(HttpStatus.FORBIDDEN, "이용 제한 기간에는 모임에 참가하거나 모임을 열 수 없습니다."),
	CREATE_RESTRICTED(HttpStatus.FORBIDDEN, "모임 개설 제한 기간에는 모임을 열 수 없습니다."),
	ACTIVE_MEETING_LIMIT(HttpStatus.CONFLICT, "진행 중인 모임은 3개까지 열 수 있습니다."),
	HOST_SCHEDULE_CONFLICT(HttpStatus.CONFLICT, "같은 집합 시각에 이미 진행 중인 모임이 있습니다. 집합 시각을 바꿔 주세요."),
	REQUEST_IN_PROGRESS(HttpStatus.CONFLICT, "같은 요청을 처리하고 있습니다. 잠시 뒤 다시 시도해 주세요."),
	INVALID_IDEMPOTENCY_KEY(HttpStatus.BAD_REQUEST, "요청 키가 없거나 형식이 올바르지 않습니다. 앱을 최신 버전으로 업데이트해 주세요."),
	IDEMPOTENCY_KEY_REUSED(HttpStatus.UNPROCESSABLE_CONTENT, "이미 모임이 만들어졌습니다. 내 모임에서 확인하고 수정해 주세요."),

	// 지도
	MAP_AREA_TOO_LARGE(HttpStatus.BAD_REQUEST, "지도를 더 확대해 주세요."),

	// 모임 조회
	MEETING_NOT_FOUND(HttpStatus.NOT_FOUND, "모임을 찾을 수 없습니다."),

	// 모임 수정
	NOT_MEETING_HOST(HttpStatus.FORBIDDEN, "방장만 할 수 있습니다."),
	MEETING_NOT_EDITABLE(HttpStatus.CONFLICT, "이미 시작했거나 종료·취소된 모임은 수정할 수 없습니다."),
	MEETING_HAS_PARTICIPANTS(HttpStatus.CONFLICT, "승인된 참가자가 있으면 설명과 정원만 수정할 수 있습니다."),
	CAPACITY_BELOW_APPROVED(HttpStatus.CONFLICT, "정원은 현재 인원보다 적게 줄일 수 없습니다."),

	// 모임 종료
	MEETING_END_TOO_EARLY(HttpStatus.CONFLICT, "체크인이 마감된 뒤에 종료할 수 있습니다."),

	// 모임 취소
	CANCEL_REQUIRES_AGREEMENT(HttpStatus.CONFLICT, "승인된 참가자가 있는 모임은 바로 취소할 수 없습니다."),
	PENDING_APPLICATIONS_EXIST(HttpStatus.CONFLICT, "승인을 기다리는 신청을 모두 거절한 뒤 취소할 수 있습니다."),

	// 모임 취소 동의
	CANCEL_REQUEST_NOT_NEEDED(HttpStatus.CONFLICT, "승인된 참가자가 없는 모임은 동의 없이 바로 취소할 수 있습니다."),
	CANCEL_REQUEST_TOO_LATE(HttpStatus.CONFLICT, "집합 시각이 지나 취소를 요청할 수 없습니다."),
	CANCEL_REQUEST_IN_PROGRESS(HttpStatus.CONFLICT, "참가자에게 취소 동의를 받고 있는 모임입니다. 결과가 나온 뒤 다시 시도해 주세요."),
	CANCEL_REQUEST_NOT_FOUND(HttpStatus.NOT_FOUND, "취소 요청을 찾을 수 없습니다."),
	CANCEL_REQUEST_CLOSED(HttpStatus.CONFLICT, "이미 끝난 취소 요청입니다."),
	NOT_MEETING_PARTICIPANT(HttpStatus.FORBIDDEN, "승인된 참가자만 할 수 있습니다."),
	ALREADY_VOTED(HttpStatus.CONFLICT, "이미 투표했습니다. 투표는 바꿀 수 없습니다."),

	// 참가 신청
	HOST_CANNOT_APPLY(HttpStatus.CONFLICT, "방장은 이미 참가 중이라 신청할 수 없습니다."),
	MEETING_NOT_ACTIVE(HttpStatus.CONFLICT, "종료되거나 취소된 모임입니다."),
	MEETING_PLACE_HIDDEN(HttpStatus.CONFLICT, "모임 장소에 문제가 있어 새 신청을 받지 않는 모임입니다."),
	APPLICATION_CLOSED(HttpStatus.CONFLICT, "참가 신청이 마감된 모임입니다."), MEETING_FULL(HttpStatus.CONFLICT, "정원이 찬 모임입니다."),
	PARTICIPATION_CONDITION_NOT_MET(HttpStatus.FORBIDDEN, "모임의 성별·연령대 조건에 맞지 않아 참가할 수 없습니다."),
	ALREADY_APPLIED(HttpStatus.CONFLICT, "이미 신청했거나 참가 중인 모임입니다."),
	REAPPLY_REJECTED(HttpStatus.CONFLICT, "신청이 거절된 모임에는 다시 신청할 수 없습니다."),
	REAPPLY_CANCEL_LIMIT(HttpStatus.CONFLICT, "참가를 3번 취소한 모임에는 다시 신청할 수 없습니다."),

	// 참가 승인·거절
	PARTICIPATION_NOT_FOUND(HttpStatus.NOT_FOUND, "참가 신청을 찾을 수 없습니다."),
	PARTICIPATION_NOT_PENDING(HttpStatus.CONFLICT, "이미 처리했거나 취소된 신청입니다."),
	APPLICANT_NOT_ELIGIBLE(HttpStatus.CONFLICT, "신청자가 지금 모임의 성별·연령대 조건에 맞지 않아 승인할 수 없습니다."),
	APPLICANT_NOT_AVAILABLE(HttpStatus.CONFLICT, "지금은 승인할 수 없는 신청자입니다."),

	// 참가 취소
	HOST_CANNOT_CANCEL_PARTICIPATION(HttpStatus.CONFLICT, "방장은 참가를 취소할 수 없습니다. 모임을 취소해 주세요."),
	PARTICIPATION_CANCEL_CLOSED(HttpStatus.CONFLICT, "참가 취소는 집합 10분 전까지만 할 수 있습니다.");

	private final HttpStatus status;

	private final String message;

	ErrorCode(HttpStatus status, String message) {
		this.status = status;
		this.message = message;
	}

	public HttpStatus status() {
		return this.status;
	}

	public String message() {
		return this.message;
	}

}
