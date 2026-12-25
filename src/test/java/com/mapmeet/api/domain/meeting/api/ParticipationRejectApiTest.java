package com.mapmeet.api.domain.meeting.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.Participation;
import com.mapmeet.api.domain.meeting.domain.ParticipationStatus;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.support.IntegrationTestSupport;
import org.junit.jupiter.api.Test;

import org.springframework.test.web.servlet.ResultActions;

/** 참가 거절 API. 승인과 같은 검사는 ParticipationApproveApiTest가 맡고, 여기서는 거절에도 걸려 있는지만 본다 */
class ParticipationRejectApiTest extends IntegrationTestSupport {

	@Test
	void 방장이_거절하면_승인_인원은_그대로고_그_회원은_다시_신청할_수_없다() throws Exception {
		Member host = fixtures.member();
		Meeting meeting = fixtures.meeting(host);
		Member applicant = fixtures.member();
		Participation participation = fixtures.requested(meeting, applicant);

		reject(host, meeting, participation).andExpect(status().isNoContent());

		Participation rejected = fixtures.find(Participation.class, participation.getId());
		assertThat(rejected.getStatus()).isEqualTo(ParticipationStatus.REJECTED);
		assertThat(rejected.getDecidedAt()).isEqualTo(clock.now());
		assertThat(rejected.isAutoRejected()).isFalse();
		assertThat(fixtures.find(Meeting.class, meeting.getId()).getApprovedCount()).isEqualTo(1);
		this.mockMvc.perform(post("/api/meetings/{meetingId}/participations", meeting.getId()).with(auth.as(applicant)))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("REAPPLY_REJECTED"));
	}

	@Test
	void 정원이_찬_모임의_승인_대기_신청도_거절할_수_있다() throws Exception {
		Member host = fixtures.member();
		Meeting meeting = fixtures.meeting(host, (builder) -> builder.capacity(2));
		Participation participation = fixtures.requested(meeting, fixtures.member());
		fixtures.approved(meeting, fixtures.member());

		reject(host, meeting, participation).andExpect(status().isNoContent());
	}

	@Test
	void 로그인하지_않으면_401() throws Exception {
		Meeting meeting = fixtures.meeting(fixtures.member());
		Participation participation = fixtures.requested(meeting, fixtures.member());

		this.mockMvc
			.perform(post("/api/meetings/{meetingId}/participations/{participationId}/reject", meeting.getId(),
					participation.getId()))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
	}

	@Test
	void 방장이_아니면_403_NOT_MEETING_HOST() throws Exception {
		Meeting meeting = fixtures.meeting(fixtures.member());
		Participation participation = fixtures.requested(meeting, fixtures.member());

		reject(fixtures.member(), meeting, participation).andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("NOT_MEETING_HOST"));
		assertThat(fixtures.find(Participation.class, participation.getId()).getStatus())
			.isEqualTo(ParticipationStatus.REQUESTED);
	}

	@Test
	void 이미_승인한_참가자는_거절할_수_없어_409_PARTICIPATION_NOT_PENDING() throws Exception {
		Member host = fixtures.member();
		Meeting meeting = fixtures.meeting(host);
		Participation participation = fixtures.approved(meeting, fixtures.member());

		reject(host, meeting, participation).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("PARTICIPATION_NOT_PENDING"));
		assertThat(fixtures.find(Participation.class, participation.getId()).getStatus())
			.isEqualTo(ParticipationStatus.APPROVED);
	}

	@Test
	void 신청_마감_시각이_되면_자동_거절_전이어도_409_APPLICATION_CLOSED() throws Exception {
		Member host = fixtures.member();
		Meeting meeting = fixtures.meeting(host);
		Participation participation = fixtures.requested(meeting, fixtures.member());
		clock.set(meeting.getCancelDeadlineAt());

		reject(host, meeting, participation).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("APPLICATION_CLOSED"));
		assertThat(fixtures.find(Participation.class, participation.getId()).getStatus())
			.isEqualTo(ParticipationStatus.REQUESTED);
	}

	private ResultActions reject(Member member, Meeting meeting, Participation participation) throws Exception {
		return this.mockMvc.perform(post("/api/meetings/{meetingId}/participations/{participationId}/reject",
				meeting.getId(), participation.getId())
			.with(auth.as(member)));
	}

}
