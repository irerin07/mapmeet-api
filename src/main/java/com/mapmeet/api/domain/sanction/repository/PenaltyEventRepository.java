package com.mapmeet.api.domain.sanction.repository;

import com.mapmeet.api.domain.sanction.domain.PenaltyEvent;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PenaltyEventRepository extends JpaRepository<PenaltyEvent, Long> {

	/** 이 회원의 제재가 위반을 가리키므로 제재를 먼저 지운다 */
	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("delete from PenaltyEvent p where p.member.id = :memberId")
	int deleteByMemberId(@Param("memberId") long memberId);

}
