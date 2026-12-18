package com.mapmeet.api.domain.meeting.domain;

/** 모임 취소 유형. NO_PARTICIPANTS = 참가자 없이 방장 취소, AGREED = 과반수 동의 취소, ADMIN = 운영자 취소 */
public enum CancelType {

	NO_PARTICIPANTS, AGREED, ADMIN

}
