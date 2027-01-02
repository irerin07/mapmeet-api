package com.mapmeet.api.domain.member.application;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 탈퇴하는 회원이 열었거나 참가하거나 신청한 모임 중 아직 끝나지 않은 것이 있는지 본다. {@link RestrictionHistoryChecker}처럼
 * 도메인이 서로 돌아가며 참조하지 않게 회원은 필요한 일만 정하고 모임 도메인이 구현한다. 부르는 쪽 트랜잭션에 참여한다
 */
public interface UnfinishedMeetingChecker {

	/**
	 * 신청 마감이 지났는데 이 회원의 신청이 아직 승인 대기로 남은 모임. 마감 전에 온 승인이 아직 처리되는 중일 수 있다. 일반 조회이므로 잠글 모임을
	 * 찾을 때는 트랜잭션 밖에서 부른다. 잠근 뒤에 다시 불러 빠진 모임이 없는지 확인한다
	 */
	List<Long> findMeetingIdsWithOverdueApplication(long memberId, LocalDateTime now);

	/**
	 * 탈퇴가 끝날 때까지 이 모임들에서 승인하지 못하게 한다. 앞서 온 승인은 끝나길 기다린다. 잠그는 순서가 모임 → 회원이므로 회원을 잠그기 전에
	 * 부른다
	 */
	void lockMeetings(List<Long> meetingIds);

	/** 모임과 참가 행을 잠그지 않는다. 모임을 잠근 뒤 회원을 기다리는 요청과 서로 기다리게 되기 때문이다 */
	boolean hasUnfinishedMeeting(long memberId, LocalDateTime now);

}
