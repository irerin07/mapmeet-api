package com.mapmeet.api.domain.meeting.domain;

import java.time.LocalDateTime;

import com.mapmeet.api.domain.member.domain.MemberRole;

/** 방장이 보는 신청자 목록 한 줄 (조회 결과 모양). 다른 회원에게 보여도 되는 프로필만 담는다 */
public record ApplicantRow(Long participationId, Long memberId, String nickname, MemberRole role,
		String profileImageUrl, String bio, LocalDateTime requestedAt) {

}
