package com.mapmeet.api.domain.meeting.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.support.RepositoryTestSupport;
import org.junit.jupiter.api.Test;

/**
 * 모임 개설 요청의 멱등키(화면이 보내는 고유 키)는 방장마다 한 번만 쓸 수 있다. 같은 키로 두 번째 모임이 저장되는 것을
 * uk_meeting_host_create_request_key가 마지막으로 막는다.
 */
class MeetingCreateRequestKeyConstraintTest extends RepositoryTestSupport {

	private static final String KEY = "7d3c2f2e-4b1a-4f0e-9a51-0f3b1d2c9e11";

	@Test
	void 같은_방장이_같은_키로_모임을_두_번_저장하면_DB가_거부한다() {
		Member host = fixtures.member();
		fixtures.meeting(host, (m) -> m.createRequestKey(KEY));

		assertThatThrownBy(() -> {
			fixtures.meeting(host, (m) -> m.createRequestKey(KEY));
			flushAndClear();
		}).hasStackTraceContaining("uk_meeting_host_create_request_key");
	}

	@Test
	void 다른_방장은_같은_키를_써도_저장된다() {
		Meeting first = fixtures.meeting(fixtures.member(), (m) -> m.createRequestKey(KEY));
		Meeting second = fixtures.meeting(fixtures.member(), (m) -> m.createRequestKey(KEY));
		flushAndClear();

		assertThat(em.find(Meeting.class, second.getId()).getCreateRequestKey()).isEqualTo(KEY);
		assertThat(first.getId()).isNotEqualTo(second.getId());
	}

	@Test
	void 키가_없는_모임은_여러_개여도_저장된다() {
		Member host = fixtures.member();
		fixtures.meeting(host);
		fixtures.meeting(host);

		flushAndClear();
	}

}
