package com.mapmeet.api.domain.meeting.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.mapmeet.api.domain.meeting.domain.CancelRequest;
import com.mapmeet.api.domain.meeting.domain.CancelTally;
import com.mapmeet.api.domain.meeting.domain.CancelVote;
import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.Participation;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.support.RepositoryTestSupport;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;

/** 취소 요청의 표는 방장을 뺀, 지금 승인된 참가자 것만 센다 */
class CancelTallyQueryTest extends RepositoryTestSupport {

	@Autowired
	CancelRequestRepository cancelRequestRepository;

	@Test
	void 방장과_승인_대기_신청자를_빼고_참가자의_표를_센다() {
		Meeting meeting = fixtures.meeting(fixtures.member(), (builder) -> builder.capacity(10));
		CancelRequest request = request(meeting);
		vote(request, participant(meeting), true);
		vote(request, participant(meeting), true);
		vote(request, participant(meeting), false);
		participant(meeting);
		fixtures.requested(meeting, fixtures.member());

		assertThat(tally(meeting, request)).isEqualTo(new CancelTally(4, 2, 1));
	}

	@Test
	void 참가를_취소한_사람은_표와_대상에서_빠진다() {
		Meeting meeting = fixtures.meeting(fixtures.member(), (builder) -> builder.capacity(10));
		CancelRequest request = request(meeting);
		participant(meeting);
		Member leaver = fixtures.member();
		Participation participation = fixtures.approved(meeting, leaver);
		vote(request, leaver, false);
		participation.cancel(clock.now());

		assertThat(tally(meeting, request)).isEqualTo(new CancelTally(1, 0, 0));
	}

	@Test
	void 거절된_앞_요청과_다른_모임의_표는_세지_않는다() {
		Member member = fixtures.member();
		Meeting meeting = fixtures.meeting(fixtures.member());
		fixtures.approved(meeting, member);
		CancelRequest rejected = request(meeting);
		vote(rejected, member, false);
		rejected.settle(new CancelTally(1, 0, 1), clock.now());
		em.flush();
		CancelRequest again = request(meeting);
		Meeting other = fixtures.meeting(fixtures.member());
		fixtures.approved(other, member);
		vote(request(other), member, true);

		assertThat(tally(meeting, again)).isEqualTo(new CancelTally(1, 0, 0));
	}

	@Test
	void 참가자가_모두_나갔으면_모두_0이다() {
		Meeting meeting = fixtures.meeting(fixtures.member());

		assertThat(tally(meeting, request(meeting))).isEqualTo(new CancelTally(0, 0, 0));
	}

	private CancelTally tally(Meeting meeting, CancelRequest request) {
		flushAndClear();

		return this.cancelRequestRepository.tally(meeting.getId(), request.getId());
	}

	private CancelRequest request(Meeting meeting) {
		CancelRequest request = CancelRequest.open(meeting, "개인 사정", clock.now());
		em.persist(request);

		return request;
	}

	private Member participant(Meeting meeting) {
		Member member = fixtures.member();
		fixtures.approved(meeting, member);

		return member;
	}

	private void vote(CancelRequest request, Member member, boolean agree) {
		em.persist(new CancelVote(request, member, agree));
	}

}
