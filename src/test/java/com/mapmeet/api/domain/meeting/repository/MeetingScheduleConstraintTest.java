package com.mapmeet.api.domain.meeting.repository;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDateTime;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.support.RepositoryTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;

/**
 * 한 방장은 같은 집합 시각에 진행 중(모집중·마감) 모임을 하나만 가진다. 동시에 열거나 고쳐도 uk_meeting_active_meet_at이 막는다
 */
class MeetingScheduleConstraintTest extends RepositoryTestSupport {

	@Autowired
	MeetingRepository meetingRepository;

	private Member host;

	private Meeting existing;

	@BeforeEach
	void openOne() {
		this.host = fixtures.member();
		this.existing = fixtures.meeting(this.host);
	}

	@Test
	void 같은_시각에_모임을_또_열면_DB가_거부한다() {
		assertThatThrownBy(() -> open(this.host, this.existing.getMeetAt()))
			.hasStackTraceContaining("uk_meeting_active_meet_at");
	}

	@Test
	void 정원이_차_마감된_모임과도_겹칠_수_없다() {
		em.createNativeQuery("update meeting set status = 'FULL' where id = :id")
			.setParameter("id", this.existing.getId())
			.executeUpdate();

		assertThatThrownBy(() -> open(this.host, this.existing.getMeetAt()))
			.hasStackTraceContaining("uk_meeting_active_meet_at");
	}

	@Test
	void 시각이_다르거나_방장이_다르면_열_수_있다() {
		assertThatCode(() -> {
			open(this.host, this.existing.getMeetAt().plusMinutes(10));
			open(fixtures.member(), this.existing.getMeetAt());
		}).doesNotThrowAnyException();
	}

	@Test
	void 종료되거나_취소된_모임과는_시각이_같아도_된다() {
		this.meetingRepository.endActive(this.existing.getId(), clock.now());
		Meeting canceled = open(this.host, this.existing.getMeetAt());
		canceled.cancelWithoutParticipants(clock.now());
		em.flush();

		assertThatCode(() -> open(this.host, this.existing.getMeetAt())).doesNotThrowAnyException();
	}

	private Meeting open(Member host, LocalDateTime meetAt) {
		return fixtures.meeting(host,
				(builder) -> builder.meetAt(meetAt)
					.cancelDeadlineAt(meetAt.minusHours(2))
					.checkinStartAt(meetAt.minusMinutes(20))
					.checkinEndAt(meetAt.plusMinutes(40)));
	}

}
