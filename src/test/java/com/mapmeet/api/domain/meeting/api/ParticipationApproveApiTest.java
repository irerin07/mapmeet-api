package com.mapmeet.api.domain.meeting.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.LocalDateTime;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.MeetingStatus;
import com.mapmeet.api.domain.meeting.domain.Participation;
import com.mapmeet.api.domain.meeting.domain.ParticipationStatus;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.support.IntegrationTestSupport;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;

/** 참가 승인 API. 정원의 경계값은 MeetingSeatTest, 참가 조건의 경계값은 MeetingApplicationTest가 맡는다 */
class ParticipationApproveApiTest extends IntegrationTestSupport {

	@Autowired
	JdbcTemplate jdbcTemplate;

	@Test
	void 방장이_승인하면_승인_인원이_오르고_마지막_자리면_마감된다() throws Exception {
		Member host = fixtures.member();
		Meeting meeting = fixtures.meeting(host, (builder) -> builder.capacity(2));
		Participation participation = fixtures.requested(meeting, fixtures.member());

		approve(host, meeting.getId(), participation.getId()).andExpect(status().isNoContent());

		Participation approved = fixtures.find(Participation.class, participation.getId());
		assertThat(approved.getStatus()).isEqualTo(ParticipationStatus.APPROVED);
		assertThat(approved.getDecidedAt()).isEqualTo(clock.now());
		Meeting full = fixtures.find(Meeting.class, meeting.getId());
		assertThat(full.getApprovedCount()).isEqualTo(2);
		assertThat(full.getStatus()).isEqualTo(MeetingStatus.FULL);
	}

	@Test
	void 바로_입장으로_바뀐_모임에_남은_승인_대기_신청도_승인할_수_있다() throws Exception {
		Member host = fixtures.member();
		Meeting meeting = fixtures.meeting(host);
		Participation participation = fixtures.requested(meeting, fixtures.member());
		this.jdbcTemplate.update("update meeting set join_type = 'INSTANT' where id = ?", meeting.getId());

		approve(host, meeting.getId(), participation.getId()).andExpect(status().isNoContent());
	}

	@Test
	void 신청한_뒤_장소가_숨겨져도_이미_들어온_신청은_승인할_수_있다() throws Exception {
		Member host = fixtures.member();
		Meeting meeting = fixtures.meeting(host);
		Participation participation = fixtures.requested(meeting, fixtures.member());
		this.jdbcTemplate.update("update place set active = false where id = ?", meeting.getPlace().getId());

		approve(host, meeting.getId(), participation.getId()).andExpect(status().isNoContent());
	}

	@Test
	void 로그인하지_않으면_401() throws Exception {
		Meeting meeting = fixtures.meeting(fixtures.member());
		Participation participation = fixtures.requested(meeting, fixtures.member());

		this.mockMvc
			.perform(post("/api/meetings/{meetingId}/participations/{participationId}/approve", meeting.getId(),
					participation.getId()))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
	}

	@Test
	void 없는_모임이면_404_MEETING_NOT_FOUND() throws Exception {
		Member host = fixtures.member();
		Meeting meeting = fixtures.meeting(host);
		Participation participation = fixtures.requested(meeting, fixtures.member());

		approve(host, meeting.getId() + 1000, participation.getId()).andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("MEETING_NOT_FOUND"));
	}

	@Test
	void 방장이_아니면_신청자_본인이어도_403_NOT_MEETING_HOST() throws Exception {
		Meeting meeting = fixtures.meeting(fixtures.member());
		Member applicant = fixtures.member();
		Participation participation = fixtures.requested(meeting, applicant);

		assertStaysPending(applicant, meeting, participation, 403, "NOT_MEETING_HOST");
	}

	@Test
	void 다른_모임의_신청이면_404_PARTICIPATION_NOT_FOUND() throws Exception {
		Member host = fixtures.member();
		Meeting meeting = fixtures.meeting(host);
		Meeting otherMeeting = fixtures.meeting(fixtures.member());
		Participation participation = fixtures.requested(otherMeeting, fixtures.member());

		assertStaysPending(host, meeting, participation, 404, "PARTICIPATION_NOT_FOUND");
	}

	@Test
	void 이미_승인한_신청이면_409_PARTICIPATION_NOT_PENDING이고_인원이_또_오르지_않는다() throws Exception {
		Member host = fixtures.member();
		Meeting meeting = fixtures.meeting(host);
		Participation participation = fixtures.approved(meeting, fixtures.member());

		approve(host, meeting.getId(), participation.getId()).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("PARTICIPATION_NOT_PENDING"));
		assertThat(fixtures.find(Meeting.class, meeting.getId()).getApprovedCount()).isEqualTo(2);
	}

	@Test
	void 종료된_모임이면_409_MEETING_NOT_ACTIVE() throws Exception {
		Member host = fixtures.member();
		Meeting meeting = fixtures.meeting(host);
		Participation participation = fixtures.requested(meeting, fixtures.member());
		this.jdbcTemplate.update("update meeting set status = 'ENDED' where id = ?", meeting.getId());

		assertStaysPending(host, meeting, participation, 409, "MEETING_NOT_ACTIVE");
	}

	@Test
	void 신청_마감_시각이_되면_자동_거절_전이어도_409_APPLICATION_CLOSED() throws Exception {
		Member host = fixtures.member();
		Meeting meeting = fixtures.meeting(host);
		Participation participation = fixtures.requested(meeting, fixtures.member());
		clock.set(meeting.getCancelDeadlineAt());

		assertStaysPending(host, meeting, participation, 409, "APPLICATION_CLOSED");
	}

	@Test
	void 신청한_뒤_바뀐_참가_조건에_맞지_않으면_409_APPLICANT_NOT_ELIGIBLE() throws Exception {
		Member host = fixtures.member();
		Meeting meeting = fixtures.meeting(host);
		Participation participation = fixtures.requested(meeting, fixtures.member());
		this.jdbcTemplate.update("update meeting set gender_condition = 'FEMALE' where id = ?", meeting.getId());

		assertStaysPending(host, meeting, participation, 409, "APPLICANT_NOT_ELIGIBLE");
	}

	@Test
	void 신청한_뒤_참가_제한에_걸리면_이유_없이_409_APPLICANT_NOT_AVAILABLE이고_제한이_풀리면_승인할_수_있다() throws Exception {
		Member host = fixtures.member();
		Meeting meeting = fixtures.meeting(host);
		Member applicant = fixtures.member();
		Participation participation = fixtures.requested(meeting, applicant);
		this.jdbcTemplate.update("update member set restricted_until = ? where id = ?", clock.now().plusMinutes(1),
				applicant.getId());

		assertStaysPending(host, meeting, participation, 409, "APPLICANT_NOT_AVAILABLE");
		approve(host, meeting.getId(), participation.getId())
			.andExpect(jsonPath("$.error.message").value("지금은 승인할 수 없는 신청자입니다."));

		clock.advance(Duration.ofMinutes(1));
		approve(host, meeting.getId(), participation.getId()).andExpect(status().isNoContent());
	}

	/** V18 전에 탈퇴와 신청이 겹쳐 남은 신청이다. 탈퇴하면 생년월일이 비어 참가 조건을 볼 수 없다 */
	@Test
	void 탈퇴한_회원의_신청도_409_APPLICANT_NOT_AVAILABLE() throws Exception {
		Member host = fixtures.member();
		Member withdrawn = fixtures.member();
		this.jdbcTemplate.update("call withdraw_member(?, ?)", withdrawn.getId(), LocalDateTime.now(clock));
		Meeting meeting = fixtures.meeting(host);
		Participation participation = fixtures.requested(meeting, withdrawn);

		assertStaysPending(host, meeting, participation, 409, "APPLICANT_NOT_AVAILABLE");
	}

	@Test
	void 신청한_뒤_영구_정지된_회원도_409_APPLICANT_NOT_AVAILABLE() throws Exception {
		Member host = fixtures.member();
		Meeting meeting = fixtures.meeting(host);
		Member applicant = fixtures.member();
		Participation participation = fixtures.requested(meeting, applicant);
		this.jdbcTemplate.update("update member set status = 'BANNED' where id = ?", applicant.getId());

		assertStaysPending(host, meeting, participation, 409, "APPLICANT_NOT_AVAILABLE");
	}

	@Test
	void 정원이_찼으면_409_MEETING_FULL() throws Exception {
		Member host = fixtures.member();
		Meeting meeting = fixtures.meeting(host, (builder) -> builder.capacity(2));
		Participation participation = fixtures.requested(meeting, fixtures.member());
		fixtures.approved(meeting, fixtures.member());

		assertStaysPending(host, meeting, participation, 409, "MEETING_FULL");
		assertThat(fixtures.find(Meeting.class, meeting.getId()).getApprovedCount()).isEqualTo(2);
	}

	/** 승인이 거부되고 신청은 승인 대기로 남는다 */
	private void assertStaysPending(Member member, Meeting meeting, Participation participation, int status,
			String code) throws Exception {
		approve(member, meeting.getId(), participation.getId()).andExpect(status().is(status))
			.andExpect(jsonPath("$.error.code").value(code));

		assertThat(fixtures.find(Participation.class, participation.getId()).getStatus())
			.isEqualTo(ParticipationStatus.REQUESTED);
	}

	private ResultActions approve(Member member, long meetingId, long participationId) throws Exception {
		return this.mockMvc.perform(
				post("/api/meetings/{meetingId}/participations/{participationId}/approve", meetingId, participationId)
					.with(auth.as(member)));
	}

}
