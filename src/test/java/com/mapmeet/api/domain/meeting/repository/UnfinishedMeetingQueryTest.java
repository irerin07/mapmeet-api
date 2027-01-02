package com.mapmeet.api.domain.meeting.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.Participation;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.support.RepositoryTestSupport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.beans.factory.annotation.Autowired;

/** 탈퇴를 막는 모임: 이 회원이 열었거나 참가하거나 신청한 모임 중 아직 끝나지 않은 것 */
class UnfinishedMeetingQueryTest extends RepositoryTestSupport {

	@Autowired
	ParticipationRepository participationRepository;

	@Test
	void 연_모임과_승인된_모임과_승인을_기다리는_모임은_끝나지_않은_모임이다() {
		Member host = fixtures.member();
		Member approved = fixtures.member();
		Member waiting = fixtures.member();
		Meeting meeting = fixtures.meeting(host);
		fixtures.approved(meeting, approved);
		fixtures.requested(meeting, waiting);

		assertThat(existsUnfinished(host)).isTrue();
		assertThat(existsUnfinished(approved)).isTrue();
		assertThat(existsUnfinished(waiting)).isTrue();
	}

	@Test
	void 정원이_차_마감된_모임도_끝나지_않은_모임이다() {
		Member host = fixtures.member();
		Meeting meeting = fixtures.meeting(host, (builder) -> builder.capacity(2));
		fixtures.approved(meeting, fixtures.member());

		assertThat(existsUnfinished(host)).isTrue();
	}

	@ParameterizedTest
	@ValueSource(strings = { "status = 'ENDED', ended_at = meet_at",
			"status = 'CANCELED', canceled_at = meet_at, cancel_type = 'ADMIN'" })
	void 종료되거나_취소된_모임은_끝난_모임이다(String finished) {
		Member host = fixtures.member();
		Member approved = fixtures.member();
		Meeting meeting = fixtures.meeting(host);
		fixtures.approved(meeting, approved);
		em.createNativeQuery("update meeting set " + finished + " where id = :id")
			.setParameter("id", meeting.getId())
			.executeUpdate();

		assertThat(existsUnfinished(host)).isFalse();
		assertThat(existsUnfinished(approved)).isFalse();
	}

	@Test
	void 거절되거나_취소한_신청과_다른_회원의_모임은_보지_않는다() {
		Member rejected = fixtures.member();
		Member canceled = fixtures.member();
		Meeting meeting = fixtures.meeting(fixtures.member());
		this.participationRepository.rejectPending(fixtures.requested(meeting, rejected).getId(), clock.now());
		Participation participation = fixtures.requested(meeting, canceled);
		participation.cancel(clock.now());
		flushAndClear();

		assertThat(existsUnfinished(rejected)).isFalse();
		assertThat(existsUnfinished(canceled)).isFalse();
		assertThat(existsUnfinished(fixtures.member())).isFalse();
	}

	private boolean existsUnfinished(Member member) {
		return this.participationRepository.existsUnfinished(member.getId(), clock.now());
	}

}
