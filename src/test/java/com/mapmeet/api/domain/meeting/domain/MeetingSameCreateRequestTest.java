package com.mapmeet.api.domain.meeting.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

/** 같은 멱등키로 다시 온 개설 요청이 이 모임을 만든 요청과 같은 내용인지 판단한다 */
class MeetingSameCreateRequestTest {

	private static final LocalDateTime MEET_AT = LocalDateTime.of(2027, 1, 10, 19, 0);

	private static final String HASH = "a".repeat(64);

	private static final String OTHER_HASH = "b".repeat(64);

	@Test
	void 처음_요청과_해시가_같으면_같은_요청이다() {
		assertThat(meeting(HASH).isCreatedFrom(HASH)).isTrue();
	}

	@Test
	void 처음_요청과_해시가_다르면_다른_요청이다() {
		assertThat(meeting(HASH).isCreatedFrom(OTHER_HASH)).isFalse();
	}

	@Test
	void 모임을_수정한_뒤에도_처음_요청의_해시로_판단한다() {
		Meeting meeting = meeting(HASH);
		MeetingEditDraft draft = new MeetingEditDraft(meeting);
		draft.title = "바꾼 제목";
		meeting.edit(draft.build());

		assertThat(meeting.isCreatedFrom(HASH)).isTrue();
		assertThat(meeting.isCreatedFrom(OTHER_HASH)).isFalse();
	}

	@Test
	void 해시가_없는_옛_모임은_비교할_수_없어_같은_요청으로_본다() {
		assertThat(meeting(null).isCreatedFrom(OTHER_HASH)).isTrue();
	}

	private static Meeting meeting(String createRequestHash) {
		return Meeting.builder()
			.title("저녁 모임")
			.description("같이 저녁 먹어요")
			.meetAt(MEET_AT)
			.cancelDeadlineAt(MEET_AT.minusHours(2))
			.checkinStartAt(MEET_AT.minusMinutes(20))
			.checkinEndAt(MEET_AT.plusMinutes(40))
			.createRequestHash(createRequestHash)
			.build();
	}

}
