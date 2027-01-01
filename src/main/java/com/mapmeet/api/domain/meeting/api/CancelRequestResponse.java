package com.mapmeet.api.domain.meeting.api;

import java.time.LocalDateTime;

import com.mapmeet.api.domain.meeting.application.CancelRequestDetail;
import com.mapmeet.api.domain.meeting.domain.CancelRequestStatus;

/** 마지막 취소 요청. 투표하지 않았으면 myVote가 null이다 */
public record CancelRequestResponse(Long cancelRequestId, String reason, CancelRequestStatus status,
		LocalDateTime expiresAt, boolean silenceCountsAsAgreement, Boolean myVote) {

	static CancelRequestResponse from(CancelRequestDetail detail) {
		return new CancelRequestResponse(detail.request().getId(), detail.request().getReason(),
				detail.request().getStatus(), detail.request().getExpiresAt(), detail.silenceCountsAsAgreement(),
				detail.myVote());
	}

}
