package com.mapmeet.api.domain.meeting.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.Participation;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.support.RepositoryTestSupport;
import org.junit.jupiter.api.Test;

/**
 * 재신청 제한의 마지막 안전장치(trg_participation_reapply). 애플리케이션 쪽 판단은 ApplicationHistoryTest, 거절된
 * 모임 재신청을 막는 트리거는 EntityMappingTest가 맡는다.
 */
class ReapplyTriggerTest extends RepositoryTestSupport {

	@Test
	void 취소를_2번_한_모임에는_다시_신청할_수_있다() {
		Meeting meeting = fixtures.meeting(fixtures.member());
		Member member = fixtures.member();
		cancelTimes(meeting, member, 2);

		assertThat(fixtures.requested(meeting, member).getId()).isNotNull();
	}

	@Test
	void 취소를_3번_한_모임에는_DB가_신청을_거부한다() {
		Meeting meeting = fixtures.meeting(fixtures.member());
		Member member = fixtures.member();
		cancelTimes(meeting, member, 3);

		assertThatThrownBy(() -> fixtures.requested(meeting, member)).hasStackTraceContaining("REAPPLY_CANCEL_LIMIT");
	}

	/** 재신청을 막는 것은 방장이 거절한 경우뿐이다 (2026-12-27 결정) */
	@Test
	void 자동_거절된_모임에는_다시_신청할_수_있다() {
		Meeting meeting = fixtures.meeting(fixtures.member());
		Member member = fixtures.member();
		fixtures.requested(meeting, member).rejectAutomatically(clock.now());
		em.flush();

		assertThat(fixtures.requested(meeting, member).getId()).isNotNull();
	}

	@Test
	void 자동_거절된_뒤_방장이_거절한_모임에는_DB가_신청을_거부한다() {
		Meeting meeting = fixtures.meeting(fixtures.member());
		Member member = fixtures.member();
		fixtures.requested(meeting, member).rejectAutomatically(clock.now());
		em.flush();
		fixtures.requested(meeting, member).reject(clock.now());
		em.flush();

		assertThatThrownBy(() -> fixtures.requested(meeting, member)).hasStackTraceContaining("REAPPLY_REJECTED");
	}

	private void cancelTimes(Meeting meeting, Member member, int times) {
		for (int i = 0; i < times; i++) {
			Participation participation = fixtures.requested(meeting, member);
			em.flush();
			em.createNativeQuery("update participation set status = 'CANCELED' where id = :id")
				.setParameter("id", participation.getId())
				.executeUpdate();
		}
	}

}
