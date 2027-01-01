package com.mapmeet.api.domain.meeting.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.support.RepositoryTestSupport;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;

/** 개설을 막을지 정하려고 최근 30일 안에 동의로 취소한 모임을 센다 */
class RecentAgreedCancelQueryTest extends RepositoryTestSupport {

	@Autowired
	MeetingRepository meetingRepository;

	@Test
	void 최근_30일_안에_동의로_취소한_모임만_센다() {
		Member host = fixtures.member();
		LocalDateTime now = clock.now();
		canceled(host, "AGREED", now);
		canceled(host, "AGREED", now.minusDays(30).plusSeconds(1));
		canceled(host, "AGREED", now.minusDays(30));
		canceled(host, "NO_PARTICIPANTS", now);
		canceled(host, "ADMIN", now);
		canceled(fixtures.member(), "AGREED", now);
		fixtures.meeting(host);

		assertThat(this.meetingRepository.countRecentCancelsByAgreement(host.getId(), now)).isEqualTo(2);
	}

	private void canceled(Member host, String cancelType, LocalDateTime canceledAt) {
		Meeting meeting = fixtures.meeting(host);
		flushAndClear();
		em.createNativeQuery(
				"update meeting set status = 'CANCELED', cancel_type = :type, canceled_at = :canceledAt where id = :id")
			.setParameter("type", cancelType)
			.setParameter("canceledAt", canceledAt)
			.setParameter("id", meeting.getId())
			.executeUpdate();
	}

}
