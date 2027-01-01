package com.mapmeet.api.domain.meeting.application;

import com.mapmeet.api.domain.meeting.repository.MeetingRepository;
import com.mapmeet.api.domain.member.application.MemberReader;
import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Component;

/**
 * 모임 취소·수정·취소 요청이 본 작업 앞에 따로 커밋하는 준비 작업(신청 자동 거절, 시간이 다 된 취소 요청 끝내기)을 해도 되는 요청인지 본다. 잠그지
 * 않으므로 본 작업은 모임을 잠근 뒤 다시 확인하고, 401·404·403도 거기서 낸다
 */
@Component
@RequiredArgsConstructor
class HostCheck {

	private final MemberReader memberReader;

	private final MeetingRepository meetingRepository;

	/** 탈퇴하지 않은 이 모임의 방장인지. 탈퇴한 뒤에도 액세스 토큰은 만료까지 남는다 */
	boolean isActiveHost(long memberId, long meetingId) {
		return this.memberReader.isActive(memberId) && this.meetingRepository.existsByIdAndHostId(meetingId, memberId);
	}

}
