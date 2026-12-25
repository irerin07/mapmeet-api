package com.mapmeet.api.domain.meeting.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import org.springframework.test.util.ReflectionTestUtils;

/** 모임 수정 규칙. 집합 시각 전까지 고칠 수 있고, 승인된 참가자가 있으면 설명과 정원만 바꿀 수 있다 */
class MeetingEditTest {

	private static final LocalDateTime MEET_AT = LocalDateTime.of(2027, 1, 10, 19, 0);

	@ParameterizedTest
	@EnumSource(value = MeetingStatus.class, names = { "RECRUITING", "FULL" })
	void 모집중이거나_마감된_모임은_집합_시각_1분_전까지_수정할_수_있다(MeetingStatus status) {
		Meeting meeting = meeting(status);

		assertThat(meeting.isEditableAt(MEET_AT.minusMinutes(1))).isTrue();
	}

	@Test
	void 집합_시각이_되면_수정할_수_없다() {
		Meeting meeting = meeting(MeetingStatus.RECRUITING);

		assertThat(meeting.isEditableAt(MEET_AT)).isFalse();
	}

	@ParameterizedTest
	@EnumSource(value = MeetingStatus.class, names = { "ENDED", "CANCELED" })
	void 종료되거나_취소된_모임은_집합_시각_전이어도_수정할_수_없다(MeetingStatus status) {
		Meeting meeting = meeting(status);

		assertThat(meeting.isEditableAt(MEET_AT.minusDays(1))).isFalse();
	}

	private static Meeting meeting(MeetingStatus status) {
		Meeting meeting = Meeting.builder()
			.title("저녁 모임")
			.description("같이 저녁 먹어요")
			.meetAt(MEET_AT)
			.capacity(4)
			.cancelDeadlineAt(MEET_AT.minusHours(2))
			.checkinStartAt(MEET_AT.minusMinutes(20))
			.checkinEndAt(MEET_AT.plusMinutes(40))
			.build();
		// 종료·취소는 아직 만들지 않은 기능이라 상태를 직접 넣는다
		ReflectionTestUtils.setField(meeting, "status", status);
		return meeting;
	}

}
