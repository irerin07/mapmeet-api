package com.mapmeet.api.domain.meeting.domain;

/**
 * 출석 판정. null = 판정 전. HOST_ABSENT = 방장 불참: 체크인 마감까지 방장이 한 번도 체크인하지 않은 모임의 승인된 참가자. 참석
 * 횟수에도 노쇼에도 세지 않는다
 */
public enum Attendance {

	ATTENDED, NO_SHOW, APPEALING, CORRECTED, HOST_ABSENT

}
