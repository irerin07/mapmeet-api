package com.mapmeet.api.domain.meeting.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.Participation;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.support.IntegrationTestSupport;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/** 자동 거절된 회원의 재신청. 방장이 거절한 회원을 막는 것은 ParticipationApplyApiTest가 맡는다 */
class ReapplyAfterAutoRejectApiTest extends IntegrationTestSupport {

	@Autowired
	JdbcTemplate jdbcTemplate;

	@Test
	void 자동_거절된_회원은_신청이_다시_열린_모임에_재신청할_수_있다() throws Exception {
		Member member = fixtures.member();
		Meeting meeting = fixtures.meeting(fixtures.member());
		Participation participation = fixtures.requested(meeting, member);
		this.jdbcTemplate.update("update participation set status = 'REJECTED', auto_rejected = true where id = ?",
				participation.getId());

		this.mockMvc.perform(post("/api/meetings/{meetingId}/participations", meeting.getId()).with(auth.as(member)))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.status").value("REQUESTED"));
	}

}
