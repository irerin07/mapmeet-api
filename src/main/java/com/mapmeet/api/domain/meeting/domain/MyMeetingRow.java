package com.mapmeet.api.domain.meeting.domain;

/**
 * 내 모임·지난 모임 목록 한 줄 (조회 결과 모양).
 *
 * @param role 내가 방장인지 참가자인지
 * @param participationStatus 내 신청 상태. 승인 대기 중이면 REQUESTED
 * @param attendance 내 출석 결과. null이면 판정 전
 */
public record MyMeetingRow(MeetingListRow meeting, ParticipationRole role, ParticipationStatus participationStatus,
		Attendance attendance) {

}
