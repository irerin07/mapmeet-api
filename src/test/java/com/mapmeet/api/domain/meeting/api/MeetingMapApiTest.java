package com.mapmeet.api.domain.meeting.api;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.place.domain.Place;
import com.mapmeet.api.support.IntegrationTestSupport;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * 지도 핀 API. 보이는 모임의 조건과 경계값은 MeetingMapQueryTest, 영역 폭 경계값은 MapAreaTest가 맡는다. 여기서는 정상 흐름,
 * 기본 보기(신청 가능만), 오류 코드마다 대표 사례를 본다.
 */
class MeetingMapApiTest extends IntegrationTestSupport {

	@Autowired
	JdbcTemplate jdbcTemplate;

	@Test
	void 영역_안_장소마다_핀을_준다() throws Exception {
		Place place = fixtures.place(37.5665, 126.9780);
		fixtures.meeting(fixtures.member(), (m) -> m.place(place));

		this.mockMvc.perform(cityHall().with(auth.as(fixtures.member())))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data", hasSize(1)))
			.andExpect(jsonPath("$.data[0].placeId").value(place.getId()))
			.andExpect(jsonPath("$.data[0].name").value(place.getName()))
			.andExpect(jsonPath("$.data[0].latitude").value(37.5665))
			.andExpect(jsonPath("$.data[0].longitude").value(126.978))
			.andExpect(jsonPath("$.data[0].meetingCount").value(1));
	}

	@Test
	void 기본은_신청_가능한_모임만_세고_끄면_정원_찬_모임도_센다() throws Exception {
		Place place = fixtures.place(37.5665, 126.9780);
		Meeting full = fixtures.meeting(fixtures.member(), (m) -> m.place(place));
		this.jdbcTemplate.update("update meeting set status = 'FULL' where id = ?", full.getId());

		this.mockMvc.perform(cityHall().with(auth.as(fixtures.member())))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data", hasSize(0)));
		this.mockMvc.perform(cityHall().param("applicableOnly", "false").with(auth.as(fixtures.member())))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data[0].meetingCount").value(1));
	}

	@Test
	void 영역이_장소_핀을_주기에_너무_넓으면_400_MAP_AREA_TOO_LARGE() throws Exception {
		this.mockMvc
			.perform(get("/api/map/places").param("swLat", "37.4")
				.param("swLng", "126.8")
				.param("neLat", "37.8")
				.param("neLng", "127.0")
				.with(auth.as(fixtures.member())))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("MAP_AREA_TOO_LARGE"));
	}

	@Test
	void 남서쪽과_북동쪽이_뒤집힌_영역은_400_VALIDATION_FAILED() throws Exception {
		this.mockMvc
			.perform(get("/api/map/places").param("swLat", "37.58")
				.param("swLng", "126.96")
				.param("neLat", "37.55")
				.param("neLng", "126.99")
				.with(auth.as(fixtures.member())))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"));
	}

	@Test
	void 좌표가_숫자가_아니면_400_INVALID_REQUEST() throws Exception {
		this.mockMvc
			.perform(get("/api/map/places").param("swLat", "abc")
				.param("swLng", "126.96")
				.param("neLat", "37.58")
				.param("neLng", "126.99")
				.with(auth.as(fixtures.member())))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("INVALID_REQUEST"))
			.andExpect(jsonPath("$.error.fieldErrors").doesNotExist());
	}

	@Test
	void 축소한_지도에는_시군구마다_묶음을_준다() throws Exception {
		Place place = fixtures.place(37.5665, 126.9780, "11140");
		fixtures.meeting(fixtures.member(), (m) -> m.place(place));

		this.mockMvc.perform(get("/api/map/regions").with(auth.as(fixtures.member())))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data", hasSize(1)))
			.andExpect(jsonPath("$.data[0].districtCode").value("11140"))
			.andExpect(jsonPath("$.data[0].provinceName").value("서울특별시"))
			.andExpect(jsonPath("$.data[0].name").value("중구"))
			.andExpect(jsonPath("$.data[0].latitude").value(37.5601444))
			.andExpect(jsonPath("$.data[0].longitude").value(126.9959719))
			.andExpect(jsonPath("$.data[0].meetingCount").value(1));
	}

	@Test
	void 시군구_묶음도_기본은_신청_가능한_모임만_센다() throws Exception {
		Meeting full = fixtures.meeting(fixtures.member(), (m) -> m.place(fixtures.place(37.5665, 126.9780, "11140")));
		this.jdbcTemplate.update("update meeting set status = 'FULL' where id = ?", full.getId());

		this.mockMvc.perform(get("/api/map/regions").with(auth.as(fixtures.member())))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data", hasSize(0)));
		this.mockMvc.perform(get("/api/map/regions").param("applicableOnly", "false").with(auth.as(fixtures.member())))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data[0].meetingCount").value(1));
	}

	@Test
	void 시군구_묶음도_로그인하지_않으면_401() throws Exception {
		this.mockMvc.perform(get("/api/map/regions")).andExpect(status().isUnauthorized());
	}

	@Test
	void 넓게_축소한_지도에는_시도마다_묶음을_준다() throws Exception {
		Place place = fixtures.place(37.5665, 126.9780, "11140");
		fixtures.meeting(fixtures.member(), (m) -> m.place(place));

		this.mockMvc.perform(get("/api/map/provinces").with(auth.as(fixtures.member())))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data", hasSize(1)))
			.andExpect(jsonPath("$.data[0].provinceCode").value("11"))
			.andExpect(jsonPath("$.data[0].name").value("서울특별시"))
			.andExpect(jsonPath("$.data[0].shortName").value("서울"))
			.andExpect(jsonPath("$.data[0].latitude").value(37.6434672))
			.andExpect(jsonPath("$.data[0].longitude").value(127.0111952))
			.andExpect(jsonPath("$.data[0].meetingCount").value(1));
	}

	@Test
	void 시도_묶음도_기본은_신청_가능한_모임만_센다() throws Exception {
		Meeting full = fixtures.meeting(fixtures.member(), (m) -> m.place(fixtures.place(37.5665, 126.9780, "11140")));
		this.jdbcTemplate.update("update meeting set status = 'FULL' where id = ?", full.getId());

		this.mockMvc.perform(get("/api/map/provinces").with(auth.as(fixtures.member())))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data", hasSize(0)));
		this.mockMvc
			.perform(get("/api/map/provinces").param("applicableOnly", "false").with(auth.as(fixtures.member())))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data[0].meetingCount").value(1));
	}

	@Test
	void 시도_묶음도_로그인하지_않으면_401() throws Exception {
		this.mockMvc.perform(get("/api/map/provinces")).andExpect(status().isUnauthorized());
	}

	@Test
	void 로그인하지_않으면_401() throws Exception {
		this.mockMvc.perform(cityHall())
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
	}

	private static MockHttpServletRequestBuilder cityHall() {
		return get("/api/map/places").param("swLat", "37.55")
			.param("swLng", "126.96")
			.param("neLat", "37.58")
			.param("neLng", "126.99");
	}

}
