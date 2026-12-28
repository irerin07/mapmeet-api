package com.mapmeet.api.domain.meeting.application;

import java.time.LocalDateTime;

import com.mapmeet.api.domain.meeting.domain.OverdueApplication;
import com.mapmeet.api.domain.meeting.repository.ParticipationRepository;
import com.mapmeet.api.domain.member.application.MemberLock;
import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 신청 마감까지 승인받지 못한 신청 하나를 자동으로 거절한다. 신청마다 트랜잭션을 따로 써서 잠금을 짧게 쥔다 */
@Service
@RequiredArgsConstructor
public class OverdueApplicationRejectService {

	private final MemberLock memberLock;

	private final MeetingLock meetingLock;

	private final ParticipationRepository participationRepository;

	/**
	 * 신청자의 회원 행 → 모임 행 순으로 잠근다. 거절은 참가 행의 외래 키 때문에 회원 행도 잠그므로, 모임부터 잠그면 신청·취소와 서로 기다린다.
	 * 신청자가 탈퇴했어도 거절한다. 찾은 뒤 잠그기까지 취소되거나 신청 마감이 미뤄졌으면 그대로 둔다
	 */
	@Transactional
	public void reject(OverdueApplication application, LocalDateTime now) {
		// 트랜잭션의 첫 DB 읽기여야 한다 (MemberLock 참고). 이 앞에 조회를 넣지 않는다
		this.memberLock.lockEvenIfWithdrawn(application.memberId());
		this.meetingLock.lock(application.meetingId());

		this.participationRepository.findById(application.participationId())
			.filter((participation) -> participation.isOverdueAt(now))
			.ifPresent((participation) -> participation.rejectAutomatically(now));
	}

}
