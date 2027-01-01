package com.mapmeet.api.domain.meeting.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.mapmeet.api.domain.meeting.domain.CancelRequest;
import com.mapmeet.api.domain.meeting.domain.CancelTally;
import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.support.RepositoryTestSupport;
import org.junit.jupiter.api.Test;

/** 취소 요청 표의 제약 (V24) */
class CancelRequestConstraintTest extends RepositoryTestSupport {

	/** 정원은 방장을 포함해 999명까지다 */
	@Test
	void 참가자가_998명인_모임의_취소_요청도_저장한다() {
		Meeting meeting = fixtures.meeting(fixtures.member());
		CancelRequest request = new CancelRequest(meeting, "개인 사정", 998, meeting.getMeetAt());
		em.persist(request);
		flushAndClear();

		assertThat(em.find(CancelRequest.class, request.getId()).getEligibleCount()).isEqualTo(998);
	}

	@Test
	void 한_모임에_진행_중인_취소_요청은_하나만_저장되고_거절된_뒤에는_다시_저장된다() {
		Meeting meeting = fixtures.meeting(fixtures.member());
		CancelRequest first = new CancelRequest(meeting, "첫 번째", 1, meeting.getMeetAt());
		em.persist(first);
		em.flush();
		first.settle(new CancelTally(1, 0, 1), meeting.getMeetAt().minusHours(1));
		em.flush();

		em.persist(new CancelRequest(meeting, "두 번째", 1, meeting.getMeetAt()));
		em.flush();

		assertThatThrownBy(() -> {
			em.persist(new CancelRequest(meeting, "세 번째", 1, meeting.getMeetAt()));
			em.flush();
		}).hasStackTraceContaining("uk_cancel_request_pending");
	}

}
