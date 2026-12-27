package com.mapmeet.api.domain.meeting.application;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.repository.MeetingRepository;
import com.mapmeet.api.global.error.ApiException;
import com.mapmeet.api.global.error.ErrorCode;
import lombok.RequiredArgsConstructor;

import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.stereotype.Component;

/**
 * 같은 모임을 바꾸는 요청(수정, 종료, 취소, 신청, 승인·거절, 참가 취소)과 주기 작업을 한 줄로 세운다. 회원 행도 잠그면 서로 기다리다 멈추지 않도록
 * 항상 회원 ({@code MemberLock}) → 모임 순으로 잠근다. 이 앞에서 모임이나 참가 행을 일반 조회로 읽지 않는다. 그 시점의 옛 값을 계속
 * 보게 된다.
 */
@Component
@RequiredArgsConstructor
class MeetingLock {

	private final MeetingRepository meetingRepository;

	/**
	 * 모임 행을 잠그고 돌려준다. 없으면 404 {@code MEETING_NOT_FOUND}, 앞 요청이 3초 넘게 잠금을 쥐고 있으면 409
	 * {@code REQUEST_IN_PROGRESS}
	 */
	Meeting lock(long meetingId) {
		try {
			return this.meetingRepository.findByIdForUpdate(meetingId)
				.orElseThrow(() -> new ApiException(ErrorCode.MEETING_NOT_FOUND));
		}
		catch (PessimisticLockingFailureException ex) {
			throw new ApiException(ErrorCode.REQUEST_IN_PROGRESS);
		}
	}

}
