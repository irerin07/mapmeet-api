package com.mapmeet.api.domain.meeting.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.support.RepositoryTestSupport;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;

/** 한 모임에 승인을 기다리는 신청이 남아 있는지 */
class WaitingApplicationQueryTest extends RepositoryTestSupport {

	@Autowired
	ParticipationRepository participationRepository;

	@Test
	void 승인_대기_신청이_있으면_참이다() {
		Meeting meeting = fixtures.meeting(fixtures.member());
		fixtures.requested(meeting, fixtures.member());
		flushAndClear();

		assertThat(this.participationRepository.existsWaitingApplication(meeting.getId())).isTrue();
	}

	@Test
	void 승인되거나_거절되거나_취소된_신청과_다른_모임의_신청은_보지_않는다() {
		Meeting meeting = fixtures.meeting(fixtures.member());
		fixtures.approved(meeting, fixtures.member());
		this.participationRepository.rejectPending(fixtures.requested(meeting, fixtures.member()).getId(), clock.now());
		fixtures.requested(meeting, fixtures.member()).cancel(clock.now());
		fixtures.requested(fixtures.meeting(fixtures.member()), fixtures.member());
		flushAndClear();

		assertThat(this.participationRepository.existsWaitingApplication(meeting.getId())).isFalse();
	}

}
