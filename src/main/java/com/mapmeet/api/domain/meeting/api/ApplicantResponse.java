package com.mapmeet.api.domain.meeting.api;

import java.time.LocalDateTime;

import com.mapmeet.api.domain.meeting.domain.ApplicantRow;
import com.mapmeet.api.domain.member.domain.MemberRole;

/** 방장이 보는 신청자. admin이면 화면이 닉네임 옆에 운영자 배지를 단다 */
public record ApplicantResponse(Long participationId, Long memberId, String nickname, boolean admin,
		String profileImageUrl, String bio, LocalDateTime requestedAt) {

	static ApplicantResponse from(ApplicantRow row) {
		return new ApplicantResponse(row.participationId(), row.memberId(), row.nickname(),
				row.role() == MemberRole.ADMIN, row.profileImageUrl(), row.bio(), row.requestedAt());
	}

}
