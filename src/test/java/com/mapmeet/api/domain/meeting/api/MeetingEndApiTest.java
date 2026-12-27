package com.mapmeet.api.domain.meeting.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.MeetingStatus;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.support.IntegrationTestSupport;
import org.junit.jupiter.api.Test;

import org.springframework.test.web.servlet.ResultActions;

/** 방장의 모임 종료 API. 종료할 수 있는 시각의 경계값은 MeetingEndTest가 맡는다 */
class MeetingEndApiTest extends IntegrationTestSupport {

	@Test
	void 방장이_체크인_마감_뒤_종료하면_종료_상태와_시각이_남는다() throws Exception {
		Member host = fixtures.member();
		Meeting meeting = fixtures.meeting(host);
		clock.set(meeting.getCheckinEndAt());

		end(host, meeting.getId()).andExpect(status().isNoContent());

		Meeting ended = fixtures.find(Meeting.class, meeting.getId());
		assertThat(ended.getStatus()).isEqualTo(MeetingStatus.ENDED);
		assertThat(ended.getEndedAt()).isEqualTo(meeting.getCheckinEndAt());
	}

	@Test
	void 로그인하지_않으면_401() throws Exception {
		Meeting meeting = fixtures.meeting(fixtures.member());

		this.mockMvc.perform(post("/api/meetings/{meetingId}/end", meeting.getId()))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
	}

	@Test
	void 방장이_아니면_403_NOT_MEETING_HOST() throws Exception {
		Meeting meeting = fixtures.meeting(fixtures.member());
		Member participant = fixtures.member();
		fixtures.approved(meeting, participant);
		clock.set(meeting.getCheckinEndAt());

		end(participant, meeting.getId()).andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("NOT_MEETING_HOST"));
		assertThat(statusOf(meeting)).isEqualTo(MeetingStatus.RECRUITING);
	}

	@Test
	void 없는_모임이면_404_MEETING_NOT_FOUND() throws Exception {
		Member host = fixtures.member();
		Meeting meeting = fixtures.meeting(host);

		end(host, meeting.getId() + 1000).andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("MEETING_NOT_FOUND"));
	}

	@Test
	void 체크인_마감_전이면_409_MEETING_END_TOO_EARLY() throws Exception {
		Member host = fixtures.member();
		Meeting meeting = fixtures.meeting(host);
		clock.set(meeting.getCheckinEndAt().minusSeconds(1));

		end(host, meeting.getId()).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("MEETING_END_TOO_EARLY"));
		assertThat(statusOf(meeting)).isEqualTo(MeetingStatus.RECRUITING);
	}

	@Test
	void 이미_종료한_모임이면_409_MEETING_NOT_ACTIVE이고_종료_시각은_그대로다() throws Exception {
		Member host = fixtures.member();
		Meeting meeting = fixtures.meeting(host);
		clock.set(meeting.getCheckinEndAt());
		end(host, meeting.getId()).andExpect(status().isNoContent());
		clock.set(meeting.getCheckinEndAt().plusHours(1));

		end(host, meeting.getId()).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("MEETING_NOT_ACTIVE"));
		assertThat(fixtures.find(Meeting.class, meeting.getId()).getEndedAt()).isEqualTo(meeting.getCheckinEndAt());
	}

	private ResultActions end(Member member, long meetingId) throws Exception {
		return this.mockMvc.perform(post("/api/meetings/{meetingId}/end", meetingId).with(auth.as(member)));
	}

	private MeetingStatus statusOf(Meeting meeting) {
		return fixtures.find(Meeting.class, meeting.getId()).getStatus();
	}

}
