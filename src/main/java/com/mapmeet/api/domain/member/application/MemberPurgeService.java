package com.mapmeet.api.domain.member.application;

import com.mapmeet.api.domain.member.repository.WithdrawnMemberArchiveRepository;
import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 탈퇴하고 보관 기간이 지난 회원 한 명의 남은 개인정보와 기록을 지운다. 회원마다 트랜잭션을 따로 써서, 하나가 실패해도 앞서 지운 것은 남는다 */
@Service
@RequiredArgsConstructor
public class MemberPurgeService {

	private final MemberRecordPurger memberRecordPurger;

	private final WithdrawnMemberArchiveRepository withdrawnMemberArchiveRepository;

	/** 여러 번 불러도 된다. 회원 행은 비어 있는 채로 남아 참가·채팅 기록이 계속 가리킨다 */
	@Transactional
	public void purge(long memberId) {
		this.withdrawnMemberArchiveRepository.deleteArchive(memberId);
		this.memberRecordPurger.purgeRecords(memberId);
	}

}
