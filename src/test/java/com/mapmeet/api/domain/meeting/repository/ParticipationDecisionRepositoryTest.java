package com.mapmeet.api.domain.meeting.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import com.mapmeet.api.domain.meeting.domain.Participation;
import com.mapmeet.api.domain.meeting.domain.ParticipationStatus;
import com.mapmeet.api.support.RepositoryTestSupport;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;

/** 승인 대기 신청만 바꾸는 조건부 UPDATE. 이미 바뀐 신청은 0을 돌려주고 그대로 둔다 */
class ParticipationDecisionRepositoryTest extends RepositoryTestSupport {

	private static final LocalDateTime NOW = LocalDateTime.of(2027, 1, 4, 10, 0);

	private static final LocalDateTime LATER = NOW.plusMinutes(1);

	@Autowired
	ParticipationRepository participationRepository;

	@Test
	void 승인하면_승인_상태가_되고_결정_시각이_남는다() {
		long id = requested();

		assertThat(this.participationRepository.approvePending(id, NOW)).isOne();

		Participation approved = find(id);
		assertThat(approved.getStatus()).isEqualTo(ParticipationStatus.APPROVED);
		assertThat(approved.getDecidedAt()).isEqualTo(NOW);
		assertThat(approved.isPending()).isFalse();
	}

	@Test
	void 거절하면_거절_상태가_되고_결정_시각이_남으며_자동_거절은_아니다() {
		long id = requested();

		assertThat(this.participationRepository.rejectPending(id, NOW)).isOne();

		Participation rejected = find(id);
		assertThat(rejected.getStatus()).isEqualTo(ParticipationStatus.REJECTED);
		assertThat(rejected.getDecidedAt()).isEqualTo(NOW);
		assertThat(rejected.isAutoRejected()).isFalse();
		assertThat(rejected.isPending()).isFalse();
	}

	@Test
	void 승인_대기_신청을_취소하면_취소_상태와_시각이_남고_늦은_취소가_아니다() {
		long id = requested();

		assertThat(this.participationRepository.cancelPending(id, NOW)).isOne();

		Participation canceled = find(id);
		assertThat(canceled.getStatus()).isEqualTo(ParticipationStatus.CANCELED);
		assertThat(canceled.getCanceledAt()).isEqualTo(NOW);
		assertThat(canceled.isLateCancel()).isFalse();
	}

	@Test
	void 이미_거절된_신청은_승인하거나_취소하지_못한다() {
		long id = requested();
		this.participationRepository.rejectPending(id, NOW);

		assertThat(this.participationRepository.approvePending(id, LATER)).isZero();
		assertThat(this.participationRepository.cancelPending(id, LATER)).isZero();

		assertThat(find(id).getStatus()).isEqualTo(ParticipationStatus.REJECTED);
		assertThat(find(id).getDecidedAt()).isEqualTo(NOW);
	}

	@Test
	void 이미_승인된_참가는_거절하지도_자리를_둔_채_취소하지도_못한다() {
		long id = requested();
		this.participationRepository.approvePending(id, NOW);

		assertThat(this.participationRepository.rejectPending(id, LATER)).isZero();
		assertThat(this.participationRepository.cancelPending(id, LATER)).isZero();

		assertThat(find(id).getStatus()).isEqualTo(ParticipationStatus.APPROVED);
	}

	private long requested() {
		return fixtures.requested(fixtures.meeting(fixtures.member()), fixtures.member()).getId();
	}

	private Participation find(long id) {
		return fixtures.find(Participation.class, id);
	}

}
