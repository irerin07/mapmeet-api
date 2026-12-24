package com.mapmeet.api.domain.meeting.domain;

/**
 * 내 모임 목록에서 보는 모임의 단계. 저장하는 상태({@link MeetingStatus})가 아니라 상태와 집합 시각으로 조회할 때 정한다. 선언한 순서가
 * 내 모임 목록의 정렬 순서다. 개설 3개 제한에서 세는 '진행 중인 모임'(체크인 마감 전)과는 다른 구분이다
 */
public enum MyMeetingPhase {

	/** 진행중: 집합 시각이 됐고 아직 완료·취소되지 않음 */
	ONGOING,

	/** 모집중: 집합 시각 전. 정원이 찼거나 신청이 마감된 모임도 들어간다 */
	UPCOMING,

	/** 완료: 방장이 종료했거나, 자동 종료 시각(집합 시각 + 48시간)이 지남 */
	COMPLETED,

	/** 취소 */
	CANCELED

}
