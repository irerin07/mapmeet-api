package com.mapmeet.api.domain.meeting.domain;

/** 신청 마감 시각이 됐는데 아직 승인 대기인 신청. 회원과 모임을 먼저 잠글 수 있게 번호만 담는다 */
public record OverdueApplication(long participationId, long memberId, long meetingId) {

}
