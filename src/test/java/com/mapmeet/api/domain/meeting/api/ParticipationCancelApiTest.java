package com.mapmeet.api.domain.meeting.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.MeetingStatus;
import com.mapmeet.api.domain.meeting.domain.Participation;
import com.mapmeet.api.domain.meeting.domain.ParticipationStatus;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.support.IntegrationTestSupport;
import org.junit.jupiter.api.Test;

import org.springframework.test.web.servlet.ResultActions;

/**
 * 참가 취소 API. 기준 시각은 TestClock 기본값 2027-01-04 10:00, 픽스처 모임은 이틀 뒤 19:00 집합·2시간 전 신청 마감.
 * 시각의 경계값은 ParticipationCancelTest가 맡는다.
 */
class ParticipationCancelApiTest extends IntegrationTestSupport {

	@Test
	void 승인_대기_신청을_취소하면_취소_상태가_되고_승인_인원은_그대로다() throws Exception {
		Meeting meeting = fixtures.meeting(fixtures.member());
		Member member = fixtures.member();
		Participation participation = fixtures.requested(meeting, member);

		cancel(member, meeting).andExpect(status().isNoContent());

		Participation canceled = fixtures.find(Participation.class, participation.getId());
		assertThat(canceled.getStatus()).isEqualTo(ParticipationStatus.CANCELED);
		assertThat(canceled.getCanceledAt()).isEqualTo(clock.now());
		assertThat(fixtures.find(Meeting.class, meeting.getId()).getApprovedCount()).isEqualTo(1);
	}

	@Test
	void 로그인하지_않으면_401() throws Exception {
		Meeting meeting = fixtures.meeting(fixtures.member());

		this.mockMvc.perform(post("/api/meetings/{meetingId}/participations/me/cancel", meeting.getId()))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
	}

	@Test
	void 이_모임에_신청하지_않았으면_404_PARTICIPATION_NOT_FOUND() throws Exception {
		Meeting meeting = fixtures.meeting(fixtures.member());
		Participation others = fixtures.requested(meeting, fixtures.member());

		cancel(fixtures.member(), meeting).andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("PARTICIPATION_NOT_FOUND"));
		assertThat(fixtures.find(Participation.class, others.getId()).getStatus())
			.isEqualTo(ParticipationStatus.REQUESTED);
	}

	@Test
	void 승인된_참가자가_취소하면_자리가_나고_마감이_모집중으로_바뀐다() throws Exception {
		Meeting meeting = fixtures.meeting(fixtures.member(), (builder) -> builder.capacity(2));
		Member member = fixtures.member();
		Participation participation = fixtures.approved(meeting, member);

		cancel(member, meeting).andExpect(status().isNoContent());

		assertThat(fixtures.find(Participation.class, participation.getId()).getStatus())
			.isEqualTo(ParticipationStatus.CANCELED);
		Meeting reopened = fixtures.find(Meeting.class, meeting.getId());
		assertThat(reopened.getApprovedCount()).isEqualTo(1);
		assertThat(reopened.getStatus()).isEqualTo(MeetingStatus.RECRUITING);
	}

	private ResultActions cancel(Member member, Meeting meeting) throws Exception {
		return this.mockMvc
			.perform(post("/api/meetings/{meetingId}/participations/me/cancel", meeting.getId()).with(auth.as(member)));
	}

}
