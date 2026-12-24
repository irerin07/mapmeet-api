package com.mapmeet.api.domain.meeting.repository;

import java.time.LocalDateTime;

import com.mapmeet.api.domain.meeting.domain.MyMeetingFilter;
import com.mapmeet.api.domain.meeting.domain.MyMeetingRow;
import com.mapmeet.api.global.paging.PagedResult;

/** 회원이 개설하거나 참가한 모임을 찾는 Querydsl 쿼리. 지도와 달리 끝난 모임과 숨긴 장소의 모임도 나온다 */
public interface MyMeetingRepository {

	/** 내 모임: 개설했거나, 승인됐거나, 승인을 기다리는 모임. 내가 취소했거나 거절된 신청은 빠진다 */
	PagedResult<MyMeetingRow> findMyMeetings(long memberId, LocalDateTime now, MyMeetingFilter filter, int page,
			int size);

}
