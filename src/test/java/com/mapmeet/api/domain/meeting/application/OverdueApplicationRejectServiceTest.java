package com.mapmeet.api.domain.meeting.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.OverdueApplication;
import com.mapmeet.api.domain.meeting.domain.Participation;
import com.mapmeet.api.domain.meeting.domain.ParticipationStatus;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.support.IntegrationTestSupport;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/** 거절할 신청을 찾은 뒤 잠그기까지 상황이 바뀐 경우. 잠근 뒤의 값으로 다시 판단해야 한다 */
class OverdueApplicationRejectServiceTest extends IntegrationTestSupport {

	@Autowired
	OverdueApplicationRejectService service;

	@Autowired
	JdbcTemplate jdbcTemplate;

	@Test
	void 찾은_뒤_신청_마감이_미뤄진_신청은_거절하지_않는다() {
		Member applicant = fixtures.member();
		Meeting meeting = fixtures.meeting(fixtures.member());
		Participation participation = fixtures.requested(meeting, applicant);
		LocalDateTime foundAt = meeting.getCancelDeadlineAt();
		this.jdbcTemplate.update("update meeting set cancel_deadline_at = meet_at where id = ?", meeting.getId());

		this.service.reject(new OverdueApplication(participation.getId(), applicant.getId(), meeting.getId()), foundAt);

		assertThat(statusOf(participation)).isEqualTo(ParticipationStatus.REQUESTED);
	}

	@Test
	void 찾은_뒤_승인된_신청은_거절하지_않는다() {
		Member applicant = fixtures.member();
		Meeting meeting = fixtures.meeting(fixtures.member());
		Participation participation = fixtures.approved(meeting, applicant);

		this.service.reject(new OverdueApplication(participation.getId(), applicant.getId(), meeting.getId()),
				meeting.getCancelDeadlineAt());

		assertThat(statusOf(participation)).isEqualTo(ParticipationStatus.APPROVED);
	}

	private ParticipationStatus statusOf(Participation participation) {
		return fixtures.find(Participation.class, participation.getId()).getStatus();
	}

}
