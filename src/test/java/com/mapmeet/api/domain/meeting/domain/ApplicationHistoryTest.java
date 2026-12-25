package com.mapmeet.api.domain.meeting.domain;

import static com.mapmeet.api.domain.meeting.domain.ParticipationStatus.APPROVED;
import static com.mapmeet.api.domain.meeting.domain.ParticipationStatus.CANCELED;
import static com.mapmeet.api.domain.meeting.domain.ParticipationStatus.REJECTED;
import static com.mapmeet.api.domain.meeting.domain.ParticipationStatus.REQUESTED;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** 같은 모임에 다시 신청할 수 있는지. DB 트리거(trg_participation_reapply)가 같은 규칙을 마지막으로 지킨다 */
class ApplicationHistoryTest {

	@Test
	void 처음_신청하는_회원은_막을_이력이_없다() {
		ApplicationHistory history = new ApplicationHistory(List.of());

		assertThat(history.isInProgress()).isFalse();
		assertThat(history.isRejected()).isFalse();
		assertThat(history.isCancelLimitReached()).isFalse();
	}

	@ParameterizedTest
	@EnumSource(value = ParticipationStatus.class, names = { "REQUESTED", "APPROVED" })
	void 취소한_뒤_다시_신청해_승인_대기나_승인_상태면_진행_중인_신청이_있다(ParticipationStatus status) {
		ApplicationHistory history = new ApplicationHistory(List.of(CANCELED, status));

		assertThat(history.isInProgress()).isTrue();
	}

	@Test
	void 거절되거나_취소한_신청은_진행_중이_아니다() {
		ApplicationHistory history = new ApplicationHistory(List.of(CANCELED, REJECTED));

		assertThat(history.isInProgress()).isFalse();
	}

	@Test
	void 한_번이라도_거절됐으면_거절_이력이_있다() {
		assertThat(new ApplicationHistory(List.of(CANCELED, REJECTED)).isRejected()).isTrue();
		assertThat(new ApplicationHistory(List.of(CANCELED, REQUESTED, APPROVED)).isRejected()).isFalse();
	}

	@Test
	void 취소를_2번_한_모임에는_다시_신청할_수_있고_3번_하면_없다() {
		assertThat(new ApplicationHistory(List.of(CANCELED, CANCELED)).isCancelLimitReached()).isFalse();
		assertThat(new ApplicationHistory(List.of(CANCELED, CANCELED, CANCELED)).isCancelLimitReached()).isTrue();
	}

}
