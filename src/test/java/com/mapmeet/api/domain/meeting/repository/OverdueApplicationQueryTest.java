package com.mapmeet.api.domain.meeting.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.OverdueApplication;
import com.mapmeet.api.domain.meeting.domain.Participation;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.support.RepositoryTestSupport;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;

/** 자동 거절할 신청 찾기: 신청 마감 시각이 됐는데 아직 승인 대기인 것 */
class OverdueApplicationQueryTest extends RepositoryTestSupport {

	@Autowired
	ParticipationRepository participationRepository;

	@Test
	void 신청_마감_시각이_된_승인_대기_신청만_먼저_신청한_순으로_찾는다() {
		LocalDateTime now = clock.now();
		Meeting closedLongAgo = meetingClosingAt(now.minusDays(3));
		Meeting closedNow = meetingClosingAt(now);
		Meeting stillOpen = meetingClosingAt(now.plusSeconds(1));
		Member applicant = fixtures.member();
		Participation first = fixtures.requested(closedNow, applicant);
		Participation second = fixtures.requested(closedLongAgo, applicant);
		fixtures.requested(stillOpen, applicant);
		flushAndClear();

		assertThat(this.participationRepository.findOverdueApplications(now)).containsExactly(
				new OverdueApplication(first.getId(), applicant.getId(), closedNow.getId()),
				new OverdueApplication(second.getId(), applicant.getId(), closedLongAgo.getId()));
	}

	@Test
	void 승인되거나_거절되거나_취소된_신청은_찾지_않는다() {
		LocalDateTime now = clock.now();
		Meeting closed = meetingClosingAt(now);
		fixtures.approved(closed, fixtures.member());
		this.participationRepository.rejectPending(fixtures.requested(closed, fixtures.member()).getId(), now);
		fixtures.requested(closed, fixtures.member()).cancel(now);
		flushAndClear();

		assertThat(this.participationRepository.findOverdueApplications(now)).isEmpty();
	}

	/** 자동 거절 작업이 밀린 사이 방장이 종료해도 신청이 승인 대기로 남으면 안 된다 */
	@Test
	void 종료된_모임에_남은_신청도_찾는다() {
		LocalDateTime now = clock.now();
		Meeting ended = meetingClosingAt(now.minusDays(1));
		Participation remaining = fixtures.requested(ended, fixtures.member());
		flushAndClear();
		em.createNativeQuery("update meeting set status = 'ENDED', ended_at = meet_at where id = :id")
			.setParameter("id", ended.getId())
			.executeUpdate();

		assertThat(this.participationRepository.findOverdueApplications(now))
			.extracting(OverdueApplication::participationId)
			.containsExactly(remaining.getId());
	}

	private Meeting meetingClosingAt(LocalDateTime deadline) {
		LocalDateTime meetAt = deadline.plusHours(2);

		return fixtures.meeting(fixtures.member(),
				(m) -> m.meetAt(meetAt)
					.cancelDeadlineAt(deadline)
					.checkinStartAt(meetAt.minusMinutes(20))
					.checkinEndAt(meetAt.plusMinutes(40)));
	}

}
