package com.mapmeet.api.domain.member.application;

import java.time.LocalDateTime;

import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.domain.member.domain.RejoinRestriction;
import com.mapmeet.api.domain.member.domain.WithdrawnMemberArchive;
import com.mapmeet.api.domain.member.repository.RefreshTokenRepository;
import com.mapmeet.api.domain.member.repository.RejoinRestrictionRepository;
import com.mapmeet.api.domain.member.repository.WithdrawnMemberArchiveRepository;
import com.mapmeet.api.global.error.ApiException;
import com.mapmeet.api.global.error.ErrorCode;
import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Component;

/**
 * 회원을 탈퇴시킨다. 본인이 맞는지는 부르는 쪽이 확인한다. 참가·출석·모임·채팅 기록은 그대로 둔다. 부르는 쪽 트랜잭션에 참여한다
 */
@Component
@RequiredArgsConstructor
public class MemberWithdrawer {

	private final UnfinishedMeetingChecker unfinishedMeetingChecker;

	private final RestrictionHistoryChecker restrictionHistoryChecker;

	private final RejoinRestrictionRepository rejoinRestrictionRepository;

	private final WithdrawnMemberArchiveRepository withdrawnMemberArchiveRepository;

	private final RefreshTokenRepository refreshTokenRepository;

	/**
	 * member는 {@link MemberLock#lockActive}로 잠그고 읽은 회원이어야 한다. 그 앞에 같은 now로 찾은 마감 지난 신청의
	 * 모임도 잠가야 한다({@link UnfinishedMeetingChecker#lockMeetings}). 잠그지 않으면 마감 전에 온 승인이 탈퇴한
	 * 회원을 승인한다
	 */
	public void withdraw(Member member, LocalDateTime now) {
		if (this.unfinishedMeetingChecker.hasUnfinishedMeeting(member.getId(), now)) {
			throw new ApiException(ErrorCode.WITHDRAW_ACTIVE_MEETING);
		}

		boolean sanctioned = this.restrictionHistoryChecker.hasParticipationRestriction(member.getId());
		RejoinRestriction.onWithdrawal(member, sanctioned, now)
			.ifPresent(this.rejoinRestrictionRepository::saveOrExtend);

		this.withdrawnMemberArchiveRepository.save(WithdrawnMemberArchive.of(member, now));
		member.withdraw(now);

		this.refreshTokenRepository.deleteByMemberId(member.getId());
	}

}
