package com.mapmeet.api.domain.member.application;

import java.time.LocalDateTime;

/**
 * 탈퇴하는 회원이 열었거나 참가하거나 신청한 모임 중 아직 끝나지 않은 것이 있는지 본다. {@link RestrictionHistoryChecker}처럼
 * 도메인이 서로 돌아가며 참조하지 않게 회원은 필요한 일만 정하고 모임 도메인이 구현한다. 부르는 쪽 트랜잭션에 참여한다
 */
public interface UnfinishedMeetingChecker {

	/** 모임과 참가 행을 잠그지 않는다. 모임을 잠근 뒤 회원을 기다리는 요청과 서로 기다리게 되기 때문이다 */
	boolean hasUnfinishedMeeting(long memberId, LocalDateTime now);

}
