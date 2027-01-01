package com.mapmeet.api.domain.meeting.domain;

/** 취소 요청의 표. 대상(eligible)은 방장을 뺀, 지금 승인된 참가자다 */
public record CancelTally(long eligible, long agreed, long disagreed) {

	/** 과반이 정해지면 나머지 표를 기다리지 않는다. 모두 투표했는데 동수이거나 참가자가 모두 나갔으면 과반이 동의하지 않은 것이다 */
	public CancelRequestStatus result() {
		if (isMajority(this.agreed)) {
			return CancelRequestStatus.APPROVED;
		}

		boolean everyoneVoted = this.agreed + this.disagreed >= this.eligible;
		if (isMajority(this.disagreed) || everyoneVoted) {
			return CancelRequestStatus.REJECTED;
		}

		return CancelRequestStatus.PENDING;
	}

	/** 아직 투표하지 않은 참가자를 모두 동의로 센 표 */
	public CancelTally withSilenceAgreed() {
		return new CancelTally(this.eligible, this.eligible - this.disagreed, this.disagreed);
	}

	private boolean isMajority(long votes) {
		return votes * 2 > this.eligible;
	}

}
