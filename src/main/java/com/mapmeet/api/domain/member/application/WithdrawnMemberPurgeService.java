package com.mapmeet.api.domain.member.application;

import java.util.List;
import java.util.Set;

import com.mapmeet.api.domain.member.repository.WithdrawnMemberArchiveRepository;
import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;

/** 파기할 탈퇴 회원을 찾아 한 명씩 파기한다. 여러 번 돌거나 두 서버에서 함께 돌아도 결과가 같다 */
@Service
@RequiredArgsConstructor
public class WithdrawnMemberPurgeService {

	private final MemberRecordPurger memberRecordPurger;

	private final WithdrawnMemberArchiveRepository withdrawnMemberArchiveRepository;

	private final MemberPurgeService memberPurgeService;

	public void purgeDue() {
		findPurgedWithReportsLeft().forEach(this.memberPurgeService::purge);
	}

	/** 이미 파기했지만 그때 처리 중이라 남긴 신고가 이제 처리된 회원. 보관 정보가 없으면 이미 파기한 것이다 */
	private List<Long> findPurgedWithReportsLeft() {
		List<Long> memberIds = this.memberRecordPurger.findWithdrawnMembersWithPurgeableReports();
		Set<Long> archivedIds = this.withdrawnMemberArchiveRepository.findArchivedIdsIn(memberIds);

		return memberIds.stream().filter((memberId) -> !archivedIds.contains(memberId)).toList();
	}

}
