package com.mapmeet.api.domain.meeting.api;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.domain.place.domain.Place;
import com.mapmeet.api.support.IntegrationTestSupport;
import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 내 모임 목록 API. 단계의 경계·정렬·필터·페이징은 MyMeetingQueryTest가 맡는다 */
class MyMeetingApiTest extends IntegrationTestSupport {

	@Test
	void 내_모임을_단계와_내_역할을_붙여_페이지로_준다() throws Exception {
		Member me = fixtures.member();
		Place place = fixtures.place(37.5665, 126.9780, "11140");
		Meeting meeting = fixtures.meeting(fixtures.member(), (m) -> m.place(place));
		fixtures.requested(meeting, me);
		fixtures.meeting(fixtures.member());

		this.mockMvc.perform(get("/api/me/meetings").param("size", "10").with(auth.as(me)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data", hasSize(1)))
			.andExpect(jsonPath("$.data[0].meetingId").value(meeting.getId()))
			.andExpect(jsonPath("$.data[0].title").value(meeting.getTitle()))
			.andExpect(jsonPath("$.data[0].category.code").value("FOOD"))
			.andExpect(jsonPath("$.data[0].place.name").value(place.getName()))
			.andExpect(jsonPath("$.data[0].place.districtName").value("중구"))
			.andExpect(jsonPath("$.data[0].meetAt").value(meeting.getMeetAt().toString() + ":00"))
			.andExpect(jsonPath("$.data[0].capacity").value(4))
			.andExpect(jsonPath("$.data[0].approvedCount").value(1))
			.andExpect(jsonPath("$.data[0].status").value("RECRUITING"))
			.andExpect(jsonPath("$.data[0].applicationClosed").value(false))
			.andExpect(jsonPath("$.data[0].phase").value("UPCOMING"))
			.andExpect(jsonPath("$.data[0].role").value("PARTICIPANT"))
			.andExpect(jsonPath("$.data[0].participationStatus").value("REQUESTED"))
			.andExpect(content().string(containsString("\"attendance\":null")))
			.andExpect(jsonPath("$.page.number").value(1))
			.andExpect(jsonPath("$.page.size").value(10))
			.andExpect(jsonPath("$.page.hasNext").value(false));
	}

	@Test
	void 집합_시각이_되면_진행중이고_신청_마감으로_표시되며_단계와_역할로_고를_수_있다() throws Exception {
		Member me = fixtures.member();
		Meeting meeting = fixtures.meeting(me);
		clock.set(meeting.getMeetAt());

		this.mockMvc.perform(
				get("/api/me/meetings").param("phase", "ONGOING", "CANCELED").param("role", "HOST").with(auth.as(me)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data", hasSize(1)))
			.andExpect(jsonPath("$.data[0].phase").value("ONGOING"))
			.andExpect(jsonPath("$.data[0].applicationClosed").value(true));
		this.mockMvc.perform(get("/api/me/meetings").param("phase", "UPCOMING").with(auth.as(me)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data", hasSize(0)));
	}

	@Test
	void 종료일이_시작일보다_빠르거나_페이지_크기가_100을_넘으면_400_VALIDATION_FAILED() throws Exception {
		Member me = fixtures.member();

		this.mockMvc
			.perform(get("/api/me/meetings").param("from", "2027-01-08").param("to", "2027-01-07").with(auth.as(me)))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"))
			.andExpect(jsonPath("$.error.fieldErrors[0].field").value("period"));
		this.mockMvc.perform(get("/api/me/meetings").param("size", "101").with(auth.as(me)))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"));
	}

	@Test
	void 값_없이_보낸_필터는_고르지_않은_것으로_본다() throws Exception {
		Member me = fixtures.member();
		fixtures.meeting(me);

		this.mockMvc.perform(
				get("/api/me/meetings").param("phase", "").param("role", "").param("categoryId", "").with(auth.as(me)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data", hasSize(1)));
	}

	@Test
	void 없는_단계를_보내면_400_INVALID_REQUEST() throws Exception {
		this.mockMvc.perform(get("/api/me/meetings").param("phase", "DONE").with(auth.as(fixtures.member())))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("INVALID_REQUEST"));
	}

	@Test
	void 로그인하지_않으면_401() throws Exception {
		this.mockMvc.perform(get("/api/me/meetings"))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
	}

}
