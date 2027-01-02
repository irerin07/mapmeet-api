package com.mapmeet.api.domain.sanction.repository;

import java.util.List;

import com.mapmeet.api.domain.sanction.domain.Sanction;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SanctionRepository extends JpaRepository<Sanction, Long> {

	/** 이 회원이 7일·30일 참가 제한을 받은 적이 있는지. 받은 시점은 따지지 않고, 이의 제기로 취소된 제한은 세지 않는다 */
	@Query("""
			select count(s) > 0 from Sanction s
			where s.member.id = :memberId
			  and s.type in (com.mapmeet.api.domain.sanction.domain.SanctionType.RESTRICT_7D,
			                 com.mapmeet.api.domain.sanction.domain.SanctionType.RESTRICT_30D)
			  and s.revokedAt is null
			""")
	boolean existsParticipationRestriction(@Param("memberId") long memberId);

	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("delete from Sanction s where s.member.id = :memberId")
	int deleteByMemberId(@Param("memberId") long memberId);

	/** 이 신고들을 근거로 한 제재에서 근거만 비운다. 신고를 지우기 전에 부른다 */
	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("update Sanction s set s.report = null where s.report.id in :reportIds")
	int clearReports(@Param("reportIds") List<Long> reportIds);

}
