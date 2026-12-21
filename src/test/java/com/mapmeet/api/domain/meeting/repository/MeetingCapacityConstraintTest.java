package com.mapmeet.api.domain.meeting.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.support.RepositoryTestSupport;
import org.junit.jupiter.api.Test;

/**
 * 정원은 방장을 포함해 2~999명이거나 제한 없음(NULL)이다. DB는 ck_meeting_capacity로 범위 밖 값을 거부한다.
 */
class MeetingCapacityConstraintTest extends RepositoryTestSupport {

	@Test
	void 정원_999명은_저장된다() {
		Member host = fixtures.member();
		Meeting meeting = fixtures.meeting(host, (m) -> m.capacity(999));
		flushAndClear();

		assertThat(em.find(Meeting.class, meeting.getId()).getCapacity()).isEqualTo(999);
	}

	@Test
	void 정원_1000명은_DB가_거부한다() {
		Member host = fixtures.member();

		assertThatThrownBy(() -> fixtures.meeting(host, (m) -> m.capacity(1000)))
			.hasStackTraceContaining("ck_meeting_capacity");
	}

	@Test
	void 정원_1명은_DB가_거부한다() {
		Member host = fixtures.member();

		assertThatThrownBy(() -> fixtures.meeting(host, (m) -> m.capacity(1)))
			.hasStackTraceContaining("ck_meeting_capacity");
	}

	@Test
	void 정원_제한_없음은_정원_없이_저장된다() {
		Member host = fixtures.member();
		Meeting meeting = fixtures.meeting(host, (m) -> m.capacity(null));
		flushAndClear();

		assertThat(em.find(Meeting.class, meeting.getId()).getCapacity()).isNull();
	}

}
