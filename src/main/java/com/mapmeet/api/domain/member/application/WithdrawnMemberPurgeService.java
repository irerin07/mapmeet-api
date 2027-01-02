package com.mapmeet.api.domain.member.application;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import com.mapmeet.api.domain.member.repository.WithdrawnMemberArchiveRepository;
import com.mapmeet.api.global.error.LockFailure;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.stereotype.Service;

/** 파기할 탈퇴 회원을 찾아 한 명씩 파기한다. 여러 번 돌거나 두 서버에서 함께 돌아도 결과가 같다 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WithdrawnMemberPurgeService {

	private final Clock clock;

	private final MemberRecordPurger memberRecordPurger;

	private final WithdrawnMemberArchiveRepository withdrawnMemberArchiveRepository;

	private final MemberPurgeService memberPurgeService;

	public void purgeDue() {
		this.withdrawnMemberArchiveRepository.findMemberIdsToPurge(LocalDateTime.now(this.clock)).forEach(this::purge);
		findPurgedWithReportsLeft().forEach(this::purge);
	}

	/** 이미 파기했지만 그때 처리 중이라 남긴 신고가 이제 처리된 회원. 보관 정보가 없으면 이미 파기한 것이다 */
	private List<Long> findPurgedWithReportsLeft() {
		List<Long> memberIds = this.memberRecordPurger.findWithdrawnMembersWithPurgeableReports();
		Set<Long> archivedIds = this.withdrawnMemberArchiveRepository.findArchivedIdsIn(memberIds);

		return memberIds.stream().filter((memberId) -> !archivedIds.contains(memberId)).toList();
	}

	/** 한 명이 실패해도 나머지는 파기한다. 실패한 회원은 다음 실행에서 다시 찾는다. 다시 해도 풀리지 않을 실패는 살펴보도록 error로 남긴다 */
	private void purge(long memberId) {
		try {
			this.memberPurgeService.purge(memberId);
		}
		catch (RuntimeException ex) {
			if (LockFailure.isCauseOf(ex)) {
				log.warn("탈퇴한 회원 {}을(를) 파기하지 못해 다음 실행으로 미룹니다", memberId, ex);
			}
			else {
				log.error("탈퇴한 회원 {}을(를) 파기하지 못했습니다. 다시 해도 풀리지 않을 수 있습니다", memberId, ex);
			}
		}
	}

}
