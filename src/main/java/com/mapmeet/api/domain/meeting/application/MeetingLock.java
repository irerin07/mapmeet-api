package com.mapmeet.api.domain.meeting.application;

import java.util.Optional;
import java.util.function.Supplier;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.repository.MeetingRepository;
import com.mapmeet.api.global.error.ApiException;
import com.mapmeet.api.global.error.ErrorCode;
import lombok.RequiredArgsConstructor;

import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.stereotype.Component;

/**
 * 모임 값(조건, 일정, 인원)으로 판단하고 저장할 때까지 모임이 그대로여야 하는 요청(수정, 취소, 취소 요청과 투표·만료 처리, 신청, 승인, 승인된
 * 참가의 취소, 마감 지난 신청이 있는 회원의 탈퇴)이 쓴다. 상태만 바꾸는 종료·거절·자동 거절과 승인 대기 신청의 취소는 조건을 건 UPDATE로 끝내고
 * 잠그지 않는다. 회원 행도 잠가야 하면 항상 모임 → 회원({@code MemberLock}) 순이다. 참가 행을 넣거나 회원에게 제한을 걸 때 DB가 회원
 * 행을 잠그므로, 반대로 잠그면 서로 기다린다. 이 앞에서 모임이나 참가 행을 일반 조회로 읽지 않는다. 그 시점의 옛 값을 계속 보게 된다.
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
		return find(() -> this.meetingRepository.findByIdForUpdate(meetingId));
	}

	/**
	 * 모임을 바꾸지는 않지만 저장할 때까지 그대로여야 할 때 쓴다. 이렇게 잠근 요청끼리는 기다리지 않고, 모임을 바꾸는 요청과만 서로 기다린다. 이
	 * 잠금을 쥔 채 모임을 바꾸면 안 된다. 둘이 함께 바꾸려 하면 교착이 난다
	 */
	Meeting lockShared(long meetingId) {
		return find(() -> this.meetingRepository.findByIdForShare(meetingId));
	}

	private static Meeting find(Supplier<Optional<Meeting>> lockingRead) {
		try {
			return lockingRead.get().orElseThrow(() -> new ApiException(ErrorCode.MEETING_NOT_FOUND));
		}
		catch (PessimisticLockingFailureException ex) {
			throw new ApiException(ErrorCode.REQUEST_IN_PROGRESS);
		}
	}

}
