package com.mapmeet.api.domain.report.repository;

import java.util.List;

import com.mapmeet.api.domain.report.domain.Report;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReportRepository extends JpaRepository<Report, Long> {

	/** 이 회원이 신고했거나, 이 회원·이 회원의 메시지·이 회원의 참가 기록이 대상인 신고 중 처리가 끝난 것 */
	@Query("""
			select r.id from Report r
			left join r.targetMessage message
			left join r.targetParticipation participation
			where r.status = com.mapmeet.api.domain.report.domain.ReportStatus.RESOLVED
			  and (r.reporter.id = :memberId or r.targetMember.id = :memberId
			       or message.sender.id = :memberId or participation.member.id = :memberId)
			""")
	List<Long> findResolvedIdsRelatedTo(@Param("memberId") long memberId);

	/** 처리가 끝난 신고와 관련된 탈퇴 회원. 무엇이 관련된 신고인지는 {@code findResolvedIdsRelatedTo}와 같다 */
	@Query("""
			select m.id from Report r join r.reporter m
			where r.status = com.mapmeet.api.domain.report.domain.ReportStatus.RESOLVED and m.withdrawnAt is not null
			union
			select m.id from Report r join r.targetMember m
			where r.status = com.mapmeet.api.domain.report.domain.ReportStatus.RESOLVED and m.withdrawnAt is not null
			union
			select m.id from Report r join r.targetMessage message join message.sender m
			where r.status = com.mapmeet.api.domain.report.domain.ReportStatus.RESOLVED and m.withdrawnAt is not null
			union
			select m.id from Report r join r.targetParticipation participation join participation.member m
			where r.status = com.mapmeet.api.domain.report.domain.ReportStatus.RESOLVED and m.withdrawnAt is not null
			""")
	List<Long> findWithdrawnMemberIdsWithResolved();

}
