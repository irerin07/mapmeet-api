package com.mapmeet.api.domain.meeting.application;

import java.time.LocalDateTime;

import com.mapmeet.api.domain.meeting.domain.OverdueApplication;
import com.mapmeet.api.domain.meeting.repository.ParticipationRepository;
import com.mapmeet.api.global.error.ApiException;
import com.mapmeet.api.global.error.ErrorCode;
import lombok.RequiredArgsConstructor;

import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 신청 마감까지 승인받지 못한 신청 하나를 자동으로 거절한다. 신청마다 트랜잭션을 따로 써서, 하나가 실패해도 앞서 거절한 것은 남는다 */
@Service
@RequiredArgsConstructor
public class OverdueApplicationRejectService {

	private final ParticipationRepository participationRepository;

	/**
	 * 신청자가 탈퇴했어도 거절한다. 찾은 뒤 거절하기까지 결정·취소되거나 신청 마감이 미뤄졌으면 그대로 둔다. 다른 요청이 신청이나 모임을 3초 넘게
	 * 바꾸는 중이면 409 {@code REQUEST_IN_PROGRESS}
	 */
	@Transactional
	public void reject(OverdueApplication application, LocalDateTime now) {
		try {
			this.participationRepository.rejectOverdue(application, now);
		}
		catch (PessimisticLockingFailureException ex) {
			throw new ApiException(ErrorCode.REQUEST_IN_PROGRESS);
		}
	}

}
