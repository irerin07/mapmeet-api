package com.mapmeet.api.domain.meeting.application;

import com.mapmeet.api.domain.meeting.domain.ApplicantRow;
import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.repository.MeetingRepository;
import com.mapmeet.api.domain.meeting.repository.ParticipationRepository;
import com.mapmeet.api.global.error.ApiException;
import com.mapmeet.api.global.error.ErrorCode;
import com.mapmeet.api.global.paging.PagedResult;
import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 방장이 승인·거절을 정하려고 보는 신청자 목록 */
@Service
@RequiredArgsConstructor
public class ApplicantQueryService {

	private final MeetingRepository meetingRepository;

	private final ParticipationRepository participationRepository;

	/** 승인 대기 신청을 먼저 신청한 순으로. 누가 신청했는지는 방장만 볼 수 있다 */
	@Transactional(readOnly = true)
	public PagedResult<ApplicantRow> findApplicants(long memberId, long meetingId, int page, int size) {
		Meeting meeting = this.meetingRepository.findById(meetingId)
			.orElseThrow(() -> new ApiException(ErrorCode.MEETING_NOT_FOUND));

		if (!meeting.isHostedBy(memberId)) {
			throw new ApiException(ErrorCode.NOT_MEETING_HOST);
		}

		return this.participationRepository.findApplicants(meetingId, page, size);
	}

}
