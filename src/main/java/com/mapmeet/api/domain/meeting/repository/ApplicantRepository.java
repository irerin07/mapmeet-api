package com.mapmeet.api.domain.meeting.repository;

import com.mapmeet.api.domain.meeting.domain.ApplicantRow;
import com.mapmeet.api.global.paging.PagedResult;

/** 방장이 승인·거절할 신청자를 찾는 Querydsl 쿼리 */
public interface ApplicantRepository {

	/** 그 모임의 승인 대기 신청을 먼저 신청한 순으로 */
	PagedResult<ApplicantRow> findApplicants(long meetingId, int page, int size);

}
