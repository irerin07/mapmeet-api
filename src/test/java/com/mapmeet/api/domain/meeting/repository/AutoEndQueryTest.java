package com.mapmeet.api.domain.meeting.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.support.RepositoryTestSupport;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;

/** 자동 종료할 모임 찾기. 내 모임의 '완료'(MyMeetingQueryTest)와 같은 48시간 기준이다 */
class AutoEndQueryTest extends RepositoryTestSupport {

	@Autowired
	MeetingRepository meetingRepository;

	@Test
	void 집합_시각에서_48시간이_된_진행_중_모임만_찾는다() {
		LocalDateTime now = clock.now();
		Meeting at48Hours = meetingAt(now.minusHours(48));
		Meeting full = meetingAt(now.minusDays(5));
		setStatus(full, "status = 'FULL'");
		meetingAt(now.minusHours(48).plusSeconds(1));
		setStatus(meetingAt(now.minusDays(5)), "status = 'ENDED', ended_at = meet_at");
		setStatus(meetingAt(now.minusDays(5)), "status = 'CANCELED', canceled_at = created_at, cancel_type = 'AGREED'");

		assertThat(this.meetingRepository.findIdsToEndAutomatically(now)).containsExactlyInAnyOrder(at48Hours.getId(),
				full.getId());
	}

	private Meeting meetingAt(LocalDateTime meetAt) {
		return fixtures.meeting(fixtures.member(),
				(m) -> m.meetAt(meetAt)
					.cancelDeadlineAt(meetAt.minusHours(2))
					.checkinStartAt(meetAt.minusMinutes(20))
					.checkinEndAt(meetAt.plusMinutes(40)));
	}

	private void setStatus(Meeting meeting, String assignment) {
		em.flush();
		em.createNativeQuery("update meeting set " + assignment + " where id = :id")
			.setParameter("id", meeting.getId())
			.executeUpdate();
	}

}
