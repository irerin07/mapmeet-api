package com.mapmeet.api.domain.meeting.domain;

/**
 * 내 모임·지난 모임 목록 한 줄 (조회 결과 모양).
 *
 * @param phase 진행중·모집중·완료·취소
 * @param role 내가 방장인지 참가자인지
 * @param participationStatus 내 신청 상태. 승인 대기 중이면 REQUESTED
 * @param attendance 내 출석 결과. null이면 판정 전
 */
public record MyMeetingRow(MeetingListRow meeting, MyMeetingPhase phase, ParticipationRole role,
		ParticipationStatus participationStatus, Attendance attendance) {

	/** 쿼리는 단계를 정렬할 수 있는 순번으로 준다 */
	public MyMeetingRow(MeetingListRow meeting, Integer phaseOrder, ParticipationRole role,
			ParticipationStatus participationStatus, Attendance attendance) {
		this(meeting, MyMeetingPhase.values()[phaseOrder], role, participationStatus, attendance);
	}

}
