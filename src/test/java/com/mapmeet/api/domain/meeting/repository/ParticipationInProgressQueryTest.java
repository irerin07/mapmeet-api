package com.mapmeet.api.domain.meeting.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.Participation;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.support.RepositoryTestSupport;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;

/** 한 회원의 한 모임 진행 중(승인 대기·승인) 신청 찾기 */
class ParticipationInProgressQueryTest extends RepositoryTestSupport {

	@Autowired
	ParticipationRepository participationRepository;

	@Test
	void 취소한_뒤_다시_신청했으면_진행_중인_새_신청을_찾는다() {
		Meeting meeting = fixtures.meeting(fixtures.member());
		Member member = fixtures.member();
		fixtures.requested(meeting, member).cancel(now());
		em.flush();
		Participation current = fixtures.requested(meeting, member);
		flushAndClear();

		assertThat(this.participationRepository.findInProgress(meeting.getId(), member.getId()))
			.hasValueSatisfying((found) -> assertThat(found.getId()).isEqualTo(current.getId()));
	}

	@Test
	void 승인된_참가도_찾는다() {
		Meeting meeting = fixtures.meeting(fixtures.member());
		Member member = fixtures.member();
		Participation approved = fixtures.approved(meeting, member);
		flushAndClear();

		assertThat(this.participationRepository.findInProgress(meeting.getId(), member.getId()))
			.hasValueSatisfying((found) -> assertThat(found.getId()).isEqualTo(approved.getId()));
	}

	@Test
	void 취소했거나_거절됐거나_다른_모임의_신청은_찾지_않는다() {
		Meeting meeting = fixtures.meeting(fixtures.member());
		Member canceled = fixtures.member();
		Member rejected = fixtures.member();
		Member elsewhere = fixtures.member();
		fixtures.requested(meeting, canceled).cancel(now());
		this.participationRepository.rejectPending(fixtures.requested(meeting, rejected).getId(), now());
		fixtures.requested(fixtures.meeting(fixtures.member()), elsewhere);
		flushAndClear();

		assertThat(this.participationRepository.findInProgress(meeting.getId(), canceled.getId())).isEmpty();
		assertThat(this.participationRepository.findInProgress(meeting.getId(), rejected.getId())).isEmpty();
		assertThat(this.participationRepository.findInProgress(meeting.getId(), elsewhere.getId())).isEmpty();
	}

	private LocalDateTime now() {
		return clock.now();
	}

}
