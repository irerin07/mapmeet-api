package com.mapmeet.api.domain.report.application;

import java.util.List;

import com.mapmeet.api.domain.report.repository.ReportRepository;
import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Component;

/** 보관 기간이 지난 탈퇴 회원의 신고를 지운다. 제재가 신고를 가리키므로, 찾기와 지우기를 나눠 부르는 쪽이 그사이에 연결을 끊게 한다 */
@Component
@RequiredArgsConstructor
public class ReportPurger {

	private final ReportRepository reportRepository;

	/** 이 회원과 관련된 신고 중 처리가 끝나 지워도 되는 것 */
	public List<Long> findPurgeable(long memberId) {
		return this.reportRepository.findResolvedIdsRelatedTo(memberId);
	}

	/** 지워도 되는 신고가 있는 탈퇴 회원. 보관 기간이 지났는지는 보지 않는다 */
	public List<Long> findWithdrawnMembersWithPurgeable() {
		return this.reportRepository.findWithdrawnMemberIdsWithResolved();
	}

	public void delete(List<Long> reportIds) {
		this.reportRepository.deleteAllByIdInBatch(reportIds);
	}

}
