package com.mapmeet.api.domain.sanction.application;

import java.util.List;

import com.mapmeet.api.domain.member.application.MemberRecordPurger;
import com.mapmeet.api.domain.report.application.ReportPurger;
import com.mapmeet.api.domain.sanction.repository.PenaltyEventRepository;
import com.mapmeet.api.domain.sanction.repository.SanctionRepository;
import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Component;

/** 보관 기간이 지난 탈퇴 회원의 위반·제재와 처리가 끝난 신고를 지운다. 제재가 위반과 신고를 가리키므로 가리키는 쪽부터 지운다 */
@Component
@RequiredArgsConstructor
class SanctionPurger implements MemberRecordPurger {

	private final SanctionRepository sanctionRepository;

	private final PenaltyEventRepository penaltyEventRepository;

	private final ReportPurger reportPurger;

	@Override
	public void purgeRecords(long memberId) {
		this.sanctionRepository.deleteByMemberId(memberId);
		this.penaltyEventRepository.deleteByMemberId(memberId);

		List<Long> reportIds = this.reportPurger.findPurgeable(memberId);
		this.sanctionRepository.clearReports(reportIds);
		this.reportPurger.delete(reportIds);
	}

	@Override
	public List<Long> findWithdrawnMembersWithPurgeableReports() {
		return this.reportPurger.findWithdrawnMembersWithPurgeable();
	}

}
