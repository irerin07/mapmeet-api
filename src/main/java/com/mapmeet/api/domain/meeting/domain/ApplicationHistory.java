package com.mapmeet.api.domain.meeting.domain;

import java.util.Collections;
import java.util.List;

/**
 * 한 회원이 한 모임에 낸 신청들의 상태(자동 거절된 신청은 뺀다). 재신청할 수 있는지 판단한다. DB
 * 트리거(trg_participation_reapply)도 같은 규칙을 지킨다
 */
public record ApplicationHistory(List<ParticipationStatus> statuses) {

	/** 같은 모임 참가 취소는 3회까지. 3회 취소한 뒤에는 다시 신청할 수 없다 */
	private static final int MAX_CANCELS = 3;

	/** 승인을 기다리거나 승인된 신청이 있는지. 한 모임에 한 사람당 하나만 둔다 */
	public boolean isInProgress() {
		return this.statuses.contains(ParticipationStatus.REQUESTED)
				|| this.statuses.contains(ParticipationStatus.APPROVED);
	}

	/** 거절된 적이 있는지. 거절된 모임에는 다시 신청할 수 없다 */
	public boolean isRejected() {
		return this.statuses.contains(ParticipationStatus.REJECTED);
	}

	public boolean isCancelLimitReached() {
		return Collections.frequency(this.statuses, ParticipationStatus.CANCELED) >= MAX_CANCELS;
	}

}
