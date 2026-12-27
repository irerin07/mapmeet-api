package com.mapmeet.api.domain.meeting.api;

import java.time.Duration;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.support.IntegrationTestSupport;
import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 지난 모임 목록 API. 범위·정렬·필터·페이징은 MyMeetingQueryTest, 요청 오류는 같은 요청을 쓰는 MyMeetingApiTest가 맡는다
 */
class PastMeetingApiTest extends IntegrationTestSupport {

	@Test
	void 완료된_모임을_내_역할을_붙여_페이지로_준다() throws Exception {
		Member me = fixtures.member();
		Meeting past = fixtures.meeting(fixtures.member());
		fixtures.approved(past, me);
		clock.set(past.getMeetAt());
		clock.advance(Duration.ofHours(48));
		fixtures.meeting(me);

		this.mockMvc.perform(get("/api/me/meetings/past").param("size", "10").with(auth.as(me)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data", hasSize(1)))
			.andExpect(jsonPath("$.data[0].meetingId").value(past.getId()))
			.andExpect(jsonPath("$.data[0].phase").value("COMPLETED"))
			.andExpect(jsonPath("$.data[0].role").value("PARTICIPANT"))
			.andExpect(jsonPath("$.data[0].participationStatus").value("APPROVED"))
			.andExpect(jsonPath("$.page.size").value(10))
			.andExpect(jsonPath("$.page.hasNext").value(false));
	}

	@Test
	void 고른_역할과_단계의_지난_모임만_주고_끝나지_않은_단계를_고르면_비어_있다() throws Exception {
		Member me = fixtures.member();
		Meeting past = fixtures.meeting(me);
		clock.set(past.getMeetAt());
		clock.advance(Duration.ofHours(48));
		fixtures.meeting(me);

		this.mockMvc.perform(get("/api/me/meetings/past").param("role", "HOST").with(auth.as(me)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data", hasSize(1)));
		this.mockMvc.perform(get("/api/me/meetings/past").param("role", "PARTICIPANT").with(auth.as(me)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data", hasSize(0)));
		this.mockMvc.perform(get("/api/me/meetings/past").param("phase", "UPCOMING").with(auth.as(me)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data", hasSize(0)));
	}

	@Test
	void 로그인하지_않으면_401() throws Exception {
		this.mockMvc.perform(get("/api/me/meetings/past"))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
	}

}
