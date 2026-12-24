package com.mapmeet.api.domain.meeting.application;

import java.time.Clock;
import java.time.LocalDateTime;

import com.mapmeet.api.domain.meeting.domain.MyMeetingFilter;
import com.mapmeet.api.domain.meeting.repository.ParticipationRepository;
import com.mapmeet.api.global.paging.PagedResult;
import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 회원이 개설하거나 참가한 모임 조회 */
@Service
@RequiredArgsConstructor
public class MyMeetingQueryService {

	private final ParticipationRepository participationRepository;

	private final Clock clock;

	/** 내 모임: 개설했거나 승인됐거나 승인을 기다리는 모든 모임 */
	@Transactional(readOnly = true)
	public PagedResult<MyMeetingItem> findMyMeetings(long memberId, MyMeetingFilter filter, int page, int size) {
		LocalDateTime now = LocalDateTime.now(this.clock);

		return this.participationRepository.findMyMeetings(memberId, now, filter, page, size)
			.map((row) -> MyMeetingItem.of(row, now));
	}

	/** 지난 모임: 개설했거나 승인된 모임 중 완료·취소된 모임 */
	@Transactional(readOnly = true)
	public PagedResult<MyMeetingItem> findPastMeetings(long memberId, MyMeetingFilter filter, int page, int size) {
		LocalDateTime now = LocalDateTime.now(this.clock);

		return this.participationRepository.findPastMeetings(memberId, now, filter, page, size)
			.map((row) -> MyMeetingItem.of(row, now));
	}

}
