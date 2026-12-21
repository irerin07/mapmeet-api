package com.mapmeet.api.domain.meeting.api;

import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.domain.member.domain.MemberRole;

/** 모임 상세에 붙는 방장. 탈퇴한 회원이면 nickname이 null이다. admin이면 화면이 닉네임 옆에 운영자 배지를 단다 */
public record MeetingHostResponse(Long memberId, String nickname, boolean admin) {

	static MeetingHostResponse from(Member host) {
		return new MeetingHostResponse(host.getId(), host.getNickname(), host.getRole() == MemberRole.ADMIN);
	}

}
