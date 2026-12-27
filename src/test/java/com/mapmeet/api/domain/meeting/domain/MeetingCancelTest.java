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

	/** 48시간이 되면 자동 종료 작업이 상태를 바꾸기 전이어도 화면에는 '완료'로 나온다 */
	@Test
	void 집합_48시간_직전까지_취소할_수_있고_48시간이_되면_취소할_수_없다() {
		Meeting meeting = Meeting.builder().meetAt(NOW).capacity(4).build();
		LocalDateTime completedAt = NOW.plusHours(48);

		assertThat(meeting.isCancelableAt(completedAt.minusSeconds(1))).isTrue();
		assertThat(meeting.isCancelableAt(completedAt)).isFalse();
	}

	@Test
	void 종료되거나_취소된_모임은_취소할_수_없다() {
		Meeting ended = Meeting.builder().meetAt(NOW).capacity(4).build();
		ended.end(NOW.plusHours(1));
		Meeting canceled = Meeting.builder().meetAt(NOW).capacity(4).build();
		canceled.cancelWithoutParticipants(NOW);

		assertThat(ended.isCancelableAt(NOW.plusHours(2))).isFalse();
		assertThat(canceled.isCancelableAt(NOW.plusHours(2))).isFalse();
	}

}
