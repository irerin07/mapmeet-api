package com.mapmeet.api.domain.meeting.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.support.RepositoryTestSupport;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;

/**
 * 1인당 진행 중 모임 3개 제한에 쓰는 개수. 진행 중 = 상태가 모집중·마감이면서 체크인 마감 시각이 아직 지나지 않은 모임. 방장이 종료를 누르지 않아
 * 자동 종료를 기다리는 모임은 세지 않는다.
 */
class MeetingRepositoryTest extends RepositoryTestSupport {

	@Autowired
	MeetingRepository meetingRepository;

	@Test
	void 진행_중_모임_수는_체크인_마감_1분_전_모임을_센다() {
		Member host = fixtures.member();
		Meeting meeting = fixtures.meeting(host);

		long count = this.meetingRepository.countActiveHostedMeetings(host.getId(),
				meeting.getCheckinEndAt().minusMinutes(1));

		assertThat(count).isEqualTo(1);
	}

	@Test
	void 체크인_마감_시각이_된_모임은_진행_중_모임_수에_세지_않는다() {
		Member host = fixtures.member();
		Meeting meeting = fixtures.meeting(host);

		long count = this.meetingRepository.countActiveHostedMeetings(host.getId(), meeting.getCheckinEndAt());

		assertThat(count).isZero();
	}

	@Test
	void 종료되거나_취소된_모임은_진행_중_모임_수에_세지_않는다() {
		Member host = fixtures.member();
		Meeting ended = fixtures.meeting(host);
		Meeting canceled = fixtures.meeting(host);
		fixtures.meeting(host);
		em.createNativeQuery("update meeting set status = 'ENDED', ended_at = :now where id = :id")
			.setParameter("now", clock.now())
			.setParameter("id", ended.getId())
			.executeUpdate();
		em.createNativeQuery(
				"update meeting set status = 'CANCELED', cancel_type = 'NO_PARTICIPANTS', canceled_at = :now where id = :id")
			.setParameter("now", clock.now())
			.setParameter("id", canceled.getId())
			.executeUpdate();

		long count = this.meetingRepository.countActiveHostedMeetings(host.getId(), clock.now());

		assertThat(count).isEqualTo(1);
	}

}
