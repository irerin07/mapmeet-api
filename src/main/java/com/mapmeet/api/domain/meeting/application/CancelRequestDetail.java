package com.mapmeet.api.domain.meeting.application;

import com.mapmeet.api.domain.meeting.domain.CancelRequest;

/** 회원 한 사람이 보는 취소 요청. 투표하지 않았으면(방장은 늘) myVote가 null이다 */
public record CancelRequestDetail(CancelRequest request, boolean silenceCountsAsAgreement, Boolean myVote) {

}
