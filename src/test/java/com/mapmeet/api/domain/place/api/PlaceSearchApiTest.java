package com.mapmeet.api.domain.place.api;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.mapmeet.api.domain.place.domain.Place;
import com.mapmeet.api.support.IntegrationTestSupport;
import org.junit.jupiter.api.Test;

import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * 장소 검색 API. 찾는 조건·정렬·페이징은 PlaceSearchQueryTest, 검색어 길이는 PlaceKeywordRequestTest가 맡는다.
 * 여기서는 정상 흐름, 인증, 오류 코드마다 대표 사례를 본다.
 */
class PlaceSearchApiTest extends IntegrationTestSupport {

	@Test
	void 로그인한_회원이_검색하면_장소_목록과_page를_준다() throws Exception {
		Place place = fixtures.place("행복한카페", 37.5665, 126.9780);

		this.mockMvc.perform(cityHall("카페").with(auth.as(fixtures.member())))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data", hasSize(1)))
			.andExpect(jsonPath("$.data[0].placeId").value(place.getId()))
			.andExpect(jsonPath("$.data[0].name").value("행복한카페"))
			.andExpect(jsonPath("$.data[0].roadAddress").value("서울특별시 중구 세종대로 110"))
			.andExpect(jsonPath("$.data[0].jibunAddress").isEmpty())
			.andExpect(jsonPath("$.data[0].latitude").value(37.5665))
			.andExpect(jsonPath("$.data[0].longitude").value(126.978))
			.andExpect(jsonPath("$.page.number").value(1))
			.andExpect(jsonPath("$.page.size").value(20))
			.andExpect(jsonPath("$.page.hasNext").value(false));
	}

	@Test
	void 로그인하지_않으면_401_UNAUTHORIZED() throws Exception {
		this.mockMvc.perform(cityHall("카페"))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
	}

	@Test
	void 검색어가_한_글자면_400_VALIDATION_FAILED() throws Exception {
		this.mockMvc.perform(cityHall("역").with(auth.as(fixtures.member())))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"))
			.andExpect(jsonPath("$.error.fieldErrors[0].field").value("keyword"));
	}

	@Test
	void 영역_폭이_0_3도를_넘으면_400_MAP_AREA_TOO_LARGE() throws Exception {
		this.mockMvc
			.perform(get("/api/places").param("keyword", "카페")
				.param("swLat", "37.4")
				.param("swLng", "126.8")
				.param("neLat", "37.8")
				.param("neLng", "127.0")
				.with(auth.as(fixtures.member())))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("MAP_AREA_TOO_LARGE"));
	}

	@Test
	void 좌표가_범위를_벗어나면_어느_좌표인지_알린다() throws Exception {
		this.mockMvc
			.perform(get("/api/places").param("keyword", "카페")
				.param("swLat", "-91")
				.param("swLng", "126.96")
				.param("neLat", "37.58")
				.param("neLng", "126.99")
				.with(auth.as(fixtures.member())))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"))
			.andExpect(jsonPath("$.error.fieldErrors", hasSize(1)))
			.andExpect(jsonPath("$.error.fieldErrors[0].field").value("swLat"));
	}

	private static MockHttpServletRequestBuilder cityHall(String keyword) {
		return get("/api/places").param("keyword", keyword)
			.param("swLat", "37.55")
			.param("swLng", "126.96")
			.param("neLat", "37.58")
			.param("neLng", "126.99");
	}

}
