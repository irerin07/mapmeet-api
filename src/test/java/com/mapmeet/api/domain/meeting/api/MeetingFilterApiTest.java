package com.mapmeet.api.domain.meeting.api;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.place.domain.Place;
import com.mapmeet.api.support.IntegrationTestSupport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 지도 API 4개가 카테고리·날짜 필터를 받는지. 거르는 조건과 경계값은 MeetingFilterQueryTest, 입력 규칙은
 * MeetingFilterRequestTest가 맡는다.
 */
class MeetingFilterApiTest extends IntegrationTestSupport {

	private static final String PLACE_PINS = "/api/map/places?swLat=37.55&swLng=126.96&neLat=37.58&neLng=126.99";

	@ParameterizedTest
	@ValueSource(strings = { PLACE_PINS, "/api/map/regions", "/api/map/provinces" })
	void 지도_핀과_묶음은_고른_카테고리와_기간의_모임만_센다(String url) throws Exception {
		Place place = fixtures.place();
		Meeting food = meeting(place, "FOOD");
		meeting(place, "SPORTS");
		meeting(place, "TALK");
		String meetDate = food.getMeetAt().toLocalDate().toString();
		String nextDate = food.getMeetAt().toLocalDate().plusDays(1).toString();

		this.mockMvc.perform(
				withFoodAndSports(url).param("from", meetDate).param("to", meetDate).with(auth.as(fixtures.member())))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data[0].meetingCount").value(2));
		this.mockMvc.perform(withFoodAndSports(url).param("from", nextDate).with(auth.as(fixtures.member())))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data", hasSize(0)));
	}

	@Test
	void 장소의_모임_목록도_고른_카테고리와_기간의_모임만_준다() throws Exception {
		Place place = fixtures.place();
		Meeting food = meeting(place, "FOOD");
		meeting(place, "SPORTS");
		meeting(place, "TALK");
		String url = "/api/places/" + place.getId() + "/meetings";
		String nextDate = food.getMeetAt().toLocalDate().plusDays(1).toString();

		this.mockMvc.perform(withFoodAndSports(url).with(auth.as(fixtures.member())))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data", hasSize(2)));
		this.mockMvc.perform(withFoodAndSports(url).param("from", nextDate).with(auth.as(fixtures.member())))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data", hasSize(0)));
	}

	@ParameterizedTest
	@ValueSource(strings = { PLACE_PINS, "/api/map/regions", "/api/map/provinces", "/api/places/1/meetings" })
	void 종료일이_시작일보다_빠르면_400_VALIDATION_FAILED(String url) throws Exception {
		this.mockMvc
			.perform(get(url).param("from", "2027-01-08").param("to", "2027-01-07").with(auth.as(fixtures.member())))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"))
			.andExpect(jsonPath("$.error.fieldErrors[0].field").value("period"));
	}

	@ParameterizedTest
	@ValueSource(strings = { PLACE_PINS, "/api/map/regions", "/api/map/provinces", "/api/places/1/meetings" })
	void 날짜_형식이_아니면_400_INVALID_REQUEST(String url) throws Exception {
		this.mockMvc.perform(get(url).param("from", "2027/01/08").with(auth.as(fixtures.member())))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("INVALID_REQUEST"));
	}

	private MockHttpServletRequestBuilder withFoodAndSports(String url) {
		return get(url).param("categoryId", categoryId("FOOD"), categoryId("SPORTS"));
	}

	private Meeting meeting(Place place, String categoryCode) {
		return fixtures.meeting(fixtures.member(), (m) -> m.place(place).category(fixtures.category(categoryCode)));
	}

	private String categoryId(String code) {
		return fixtures.category(code).getId().toString();
	}

}
