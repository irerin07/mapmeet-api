package com.mapmeet.api.domain.meeting.repository;

import java.time.LocalDateTime;

import com.mapmeet.api.domain.meeting.domain.MyMeetingFilter;
import com.mapmeet.api.domain.meeting.domain.MyMeetingRow;
import com.mapmeet.api.global.paging.PagedResult;

/** 회원이 개설하거나 참가한 모임을 찾는 Querydsl 쿼리. 지도와 달리 끝난 모임과 숨긴 장소의 모임도 나온다 */
public interface MyMeetingRepository {

	/**
	 * 내 모임: 개설했거나, 승인됐거나, 승인을 기다리는 모임. 내가 취소했거나 거절된 신청과, 승인받지 못한 채 신청 마감이 지난 신청은 빠진다.
	 * 진행중·모집중·완료·취소 순이고, 앞의 둘은 집합 시각이 가까운 순, 뒤의 둘은 최근 순
	 */
	PagedResult<MyMeetingRow> findMyMeetings(long memberId, LocalDateTime now, MyMeetingFilter filter, int page,
			int size);

	/** 지난 모임: 개설했거나 승인된 모임 중 완료·취소된 모임. 집합 시각이 최근인 순 */
	PagedResult<MyMeetingRow> findPastMeetings(long memberId, LocalDateTime now, MyMeetingFilter filter, int page,
			int size);

}
