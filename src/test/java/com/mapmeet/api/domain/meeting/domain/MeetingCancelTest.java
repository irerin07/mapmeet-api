package com.mapmeet.api.domain.meeting.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

/** 방장의 모임 취소 */
class MeetingCancelTest {

	private static final LocalDateTime NOW = LocalDateTime.of(2027, 1, 4, 10, 0);

	@Test
	void 참가자_없는_모임을_취소하면_취소_상태가_되고_취소_시각과_유형이_남는다() {
		Meeting meeting = Meeting.builder().meetAt(NOW.plusDays(2)).capacity(4).build();

		meeting.cancelWithoutParticipants(NOW);

		assertThat(meeting.getStatus()).isEqualTo(MeetingStatus.CANCELED);
		assertThat(meeting.getCanceledAt()).isEqualTo(NOW);
		assertThat(meeting.getCancelType()).isEqualTo(CancelType.NO_PARTICIPANTS);
		assertThat(meeting.isActive()).isFalse();
	}

}
