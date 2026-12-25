package com.mapmeet.api.domain.meeting.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import com.jayway.jsonpath.JsonPath;
import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.Participation;
import com.mapmeet.api.domain.meeting.domain.ParticipationRole;
import com.mapmeet.api.domain.meeting.domain.ParticipationStatus;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.support.IntegrationTestSupport;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;

/**
 * 참가 신청 API. 기준 시각은 TestClock 기본값 2027-01-04 10:00, 픽스처 모임은 이틀 뒤 19:00 집합·2시간 전 신청 마감.
 * 규칙의 경계값은 MeetingApplicationTest, ApplicationHistoryTest가 맡는다.
 */
class ParticipationApplyApiTest extends IntegrationTestSupport {

	@Autowired
	JdbcTemplate jdbcTemplate;

	@Test
	void 승인제_모임에_신청하면_승인_대기로_남고_승인_인원은_그대로다() throws Exception {
		Meeting meeting = fixtures.meeting(fixtures.member());
		Member member = fixtures.member();

		String response = apply(member, meeting.getId()).andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.status").value("REQUESTED"))
			.andReturn()
			.getResponse()
			.getContentAsString();

		long participationId = ((Number) JsonPath.read(response, "$.data.participationId")).longValue();
		Participation participation = fixtures.find(Participation.class, participationId);
		assertThat(participation.getMeeting().getId()).isEqualTo(meeting.getId());
		assertThat(participation.getMember().getId()).isEqualTo(member.getId());
		assertThat(participation.getRole()).isEqualTo(ParticipationRole.PARTICIPANT);
		assertThat(participation.getStatus()).isEqualTo(ParticipationStatus.REQUESTED);
		assertThat(fixtures.find(Meeting.class, meeting.getId()).getApprovedCount()).isEqualTo(1);
	}

	@Test
	void 로그인하지_않으면_401() throws Exception {
		Meeting meeting = fixtures.meeting(fixtures.member());

		this.mockMvc.perform(post("/api/meetings/{meetingId}/participations", meeting.getId()))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
	}

	@Test
	void 없는_모임이면_404_MEETING_NOT_FOUND() throws Exception {
		Meeting meeting = fixtures.meeting(fixtures.member());

		apply(fixtures.member(), meeting.getId() + 1000).andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("MEETING_NOT_FOUND"));
	}

	private ResultActions apply(Member member, long meetingId) throws Exception {
		return this.mockMvc.perform(post("/api/meetings/{meetingId}/participations", meetingId).with(auth.as(member)));
	}

	/** 이 회원이 이 모임에 낸 신청들의 상태 (방장 행 포함, 먼저 신청한 순) */
	private List<String> statusesOf(Meeting meeting, Member member) {
		return this.jdbcTemplate.queryForList(
				"select status from participation where meeting_id = ? and member_id = ? order by id", String.class,
				meeting.getId(), member.getId());
	}

}
