package com.mapmeet.api.domain.member.application;

/**
 * 탈퇴하는 회원이 7일·30일 참가 제한을 받은 적이 있는지 본다. 제재 도메인이 회원을 참조하므로 회원이 제재를 부르면 서로 돌아가며 참조한다. 그래서
 * 회원은 필요한 일만 정하고 제재 도메인이 구현한다. 부르는 쪽 트랜잭션에 참여한다
 */
public interface RestrictionHistoryChecker {

	boolean hasParticipationRestriction(long memberId);

}
