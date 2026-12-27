package com.mapmeet.api.domain.meeting.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.support.RepositoryTestSupport;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;

/** 한 방장이 최근 24시간 안에 취소한 참가자 없는 모임의 수 */
class RecentCancelQueryTest extends RepositoryTestSupport {

	@Autowired
	MeetingRepository meetingRepository;

	/** 정확히 24시간 전에 취소한 모임은 세지 않는다 */
	@Test
	void 지금부터_24시간_안에_취소한_모임만_센다() {
		Member host = fixtures.member();
		LocalDateTime now = clock.now();
		canceledAt(host, now);
		canceledAt(host, now.minusHours(24).plusSeconds(1));
		canceledAt(host, now.minusHours(24));
		flushAndClear();

		assertThat(this.meetingRepository.countRecentCancelsWithoutParticipants(host.getId(), now)).isEqualTo(2);
	}

	@Test
	void 취소하지_않은_모임과_동의로_취소한_모임과_다른_방장의_취소는_세지_않는다() {
		Member host = fixtures.member();
		LocalDateTime now = clock.now();
		fixtures.meeting(host);
		canceledAt(fixtures.member(), now);
		Meeting agreed = canceledAt(host, now);
		flushAndClear();
		em.createNativeQuery("update meeting set cancel_type = 'AGREED' where id = :id")
			.setParameter("id", agreed.getId())
			.executeUpdate();

		assertThat(this.meetingRepository.countRecentCancelsWithoutParticipants(host.getId(), now)).isZero();
	}

	@Test
	void 운영자가_취소한_모임은_세지_않는다() {
		Member host = fixtures.member();
		LocalDateTime now = clock.now();
		Meeting canceledByAdmin = canceledAt(host, now);
		flushAndClear();
		em.createNativeQuery("update meeting set cancel_type = 'ADMIN' where id = :id")
			.setParameter("id", canceledByAdmin.getId())
			.executeUpdate();

		assertThat(this.meetingRepository.countRecentCancelsWithoutParticipants(host.getId(), now)).isZero();
	}

	private Meeting canceledAt(Member host, LocalDateTime canceledAt) {
		Meeting meeting = fixtures.meeting(host);
		meeting.cancelWithoutParticipants(canceledAt);

		return meeting;
	}

}
