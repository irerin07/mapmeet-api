package com.mapmeet.api.domain.member.application;

import java.util.List;

/**
 * 보관 기간이 지난 탈퇴 회원의 위반·제재 기록과 처리가 끝난 신고를 지운다. {@link RestrictionHistoryChecker}처럼 회원은 필요한
 * 일만 정하고 제재 도메인이 구현한다. 부르는 쪽 트랜잭션에 참여한다
 */
public interface MemberRecordPurger {

	/** 처리 중인 신고는 남긴다. 지운 신고를 근거로 한 다른 회원의 제재는 근거만 비운다 */
	void purgeRecords(long memberId);

	/** 처리가 끝난 신고가 남아 있는 탈퇴 회원. 보관 기간이 지났는지는 부르는 쪽이 가린다 */
	List<Long> findWithdrawnMembersWithPurgeableReports();

}
