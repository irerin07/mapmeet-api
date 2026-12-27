package com.mapmeet.api.domain.meeting.api;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.place.domain.Place;
import com.mapmeet.api.support.IntegrationTestSupport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 전체 모임 목록 API. 범위·순서·페이징은 MeetingListQueryTest, 필터의 경계값은 MeetingFilterQueryTest가 맡고,
 * 여기서는 정상 흐름, 기본 보기, 오류 코드마다 대표 사례를 본다.
 */
class MeetingListApiTest extends IntegrationTestSupport {

	@Test
	void 전체_모임_목록을_장소와_지역을_붙여_페이지로_준다() throws Exception {
		Place place = fixtures.place(37.5665, 126.9780, "11140");
		Meeting meeting = fixtures.meeting(fixtures.member(), (m) -> m.place(place));

		this.mockMvc.perform(get("/api/meetings").param("size", "10").with(auth.as(fixtures.member())))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data", hasSize(1)))
			.andExpect(jsonPath("$.data[0].meetingId").value(meeting.getId()))
			.andExpect(jsonPath("$.data[0].title").value(meeting.getTitle()))
			.andExpect(jsonPath("$.data[0].category.code").value("FOOD"))
			.andExpect(jsonPath("$.data[0].category.name").value("맛집"))
			.andExpect(jsonPath("$.data[0].place.placeId").value(place.getId()))
			.andExpect(jsonPath("$.data[0].place.name").value(place.getName()))
			.andExpect(jsonPath("$.data[0].place.provinceName").value("서울특별시"))
			.andExpect(jsonPath("$.data[0].place.districtName").value("중구"))
			.andExpect(jsonPath("$.data[0].meetAt").value(meeting.getMeetAt().toString() + ":00"))
			.andExpect(jsonPath("$.data[0].capacity").value(4))
			.andExpect(jsonPath("$.data[0].approvedCount").value(1))
			.andExpect(jsonPath("$.data[0].status").value("RECRUITING"))
			.andExpect(jsonPath("$.data[0].applicationClosed").value(false))
			.andExpect(jsonPath("$.page.number").value(1))
			.andExpect(jsonPath("$.page.size").value(10))
			.andExpect(jsonPath("$.page.hasNext").value(false));
	}

	@Test
	void 기본은_신청_가능한_모임만_주고_끄면_신청_마감된_모임도_마감으로_표시해_준다() throws Exception {
		Meeting meeting = fixtures.meeting(fixtures.member());
		clock.set(meeting.getCancelDeadlineAt());

		this.mockMvc.perform(get("/api/meetings").with(auth.as(fixtures.member())))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data", hasSize(0)));
		this.mockMvc.perform(get("/api/meetings").param("applicableOnly", "false").with(auth.as(fixtures.member())))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data[0].applicationClosed").value(true));
	}

	@Test
	void 고른_카테고리와_기간의_모임만_준다() throws Exception {
		Meeting food = fixtures.meeting(fixtures.member());
		fixtures.meeting(fixtures.member(), (m) -> m.category(fixtures.category("TALK")));
		String categoryId = food.getCategory().getId().toString();

		this.mockMvc.perform(get("/api/meetings").param("categoryId", categoryId).with(auth.as(fixtures.member())))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data", hasSize(1)))
			.andExpect(jsonPath("$.data[0].meetingId").value(food.getId()));
		this.mockMvc
			.perform(get("/api/meetings").param("to", food.getMeetAt().toLocalDate().minusDays(1).toString())
				.with(auth.as(fixtures.member())))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data", hasSize(0)));
	}

	@Test
	void 종료일이_시작일보다_빠르거나_페이지_크기가_100을_넘으면_400_VALIDATION_FAILED() throws Exception {
		this.mockMvc
			.perform(get("/api/meetings").param("from", "2027-01-08")
				.param("to", "2027-01-07")
				.with(auth.as(fixtures.member())))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"))
			.andExpect(jsonPath("$.error.fieldErrors[0].field").value("period"));
		this.mockMvc.perform(get("/api/meetings").param("size", "101").with(auth.as(fixtures.member())))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"));
	}

	/** 그냥 두면 categoryId[]는 첫 카테고리만 적용된 200이, 나머지는 500이 된다 */
	@ParameterizedTest
	@ValueSource(strings = { "categoryId[]", "categoryId[x]", "categoryId[300]", "categoryId[0].a" })
	void 파라미터_이름에_대괄호가_있으면_400_INVALID_REQUEST(String name) throws Exception {
		this.mockMvc.perform(get("/api/meetings").param(name, "1", "2").with(auth.as(fixtures.member())))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("INVALID_REQUEST"));
	}

	@Test
	void 로그인하지_않으면_401() throws Exception {
		this.mockMvc.perform(get("/api/meetings"))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
	}

}
