package com.mapmeet.api.domain.meeting.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.ParticipationStatus;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.support.RepositoryTestSupport;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;

/** 재신청할 수 있는지 판단하는 이력 찾기. 자동 거절은 빼고 방장의 거절은 남긴다 */
class ReapplyHistoryQueryTest extends RepositoryTestSupport {

	@Autowired
	ParticipationRepository participationRepository;

	@Test
	void 자동_거절된_뒤_다시_신청해_방장이_거절했으면_방장의_거절만_남는다() {
		Meeting meeting = fixtures.meeting(fixtures.member());
		Member member = fixtures.member();
		autoReject(fixtures.requested(meeting, member).getId());
		this.participationRepository.rejectPending(fixtures.requested(meeting, member).getId(), clock.now());
		flushAndClear();

		assertThat(this.participationRepository.findStatusesExceptAutoRejected(meeting.getId(), member.getId(),
				clock.now()))
			.containsExactly(ParticipationStatus.REJECTED);
	}

	private void autoReject(long participationId) {
		em.createNativeQuery("update participation set status = 'REJECTED', auto_rejected = true where id = :id")
			.setParameter("id", participationId)
			.executeUpdate();
	}

}
