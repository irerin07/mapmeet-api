package com.mapmeet.api.domain.member.domain;

/** 재가입 제한 사유 (제재 이력 1년, 영구 정지 5년, 탈퇴 때 진행 중인 개설 제한은 그 종료 시각까지) */
public enum RejoinRestrictionReason {

	SANCTIONED, BANNED, CREATE_RESTRICTED

}
