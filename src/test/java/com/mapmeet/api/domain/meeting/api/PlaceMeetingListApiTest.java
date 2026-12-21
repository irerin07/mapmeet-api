package com.mapmeet.api.domain.meeting.api;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.place.domain.Place;
import com.mapmeet.api.support.IntegrationTestSupport;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * 핀을 눌렀을 때 그 장소의 모임 목록 API. 보이는 모임의 조건·순서·페이징은 PlaceMeetingQueryTest가 맡고, 여기서는 정상 흐름, 응답
 * 형식, 오류 코드마다 대표 사례를 본다.
 */
class PlaceMeetingListApiTest extends IntegrationTestSupport {

	@Autowired
	JdbcTemplate jdbcTemplate;

	@Test
	void 장소의_모임_목록을_페이지로_준다() throws Exception {
		Place place = fixtures.place();
		Meeting meeting = fixtures.meeting(fixtures.member(), (m) -> m.place(place).capacity(null));

		this.mockMvc
			.perform(get("/api/places/{placeId}/meetings", place.getId()).param("size", "10")
				.with(auth.as(fixtures.member())))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data", hasSize(1)))
			.andExpect(jsonPath("$.data[0].meetingId").value(meeting.getId()))
			.andExpect(jsonPath("$.data[0].title").value(meeting.getTitle()))
			.andExpect(jsonPath("$.data[0].category.code").value("FOOD"))
			.andExpect(jsonPath("$.data[0].category.name").value("맛집"))
			.andExpect(jsonPath("$.data[0].meetAt").value(meeting.getMeetAt().toString() + ":00"))
			.andExpect(jsonPath("$.data[0].capacity").isEmpty())
			.andExpect(jsonPath("$.data[0].approvedCount").value(1))
			.andExpect(jsonPath("$.data[0].status").value("RECRUITING"))
			.andExpect(jsonPath("$.data[0].applicationClosed").value(false))
			.andExpect(jsonPath("$.page.number").value(1))
			.andExpect(jsonPath("$.page.size").value(10))
			.andExpect(jsonPath("$.page.hasNext").value(false));
	}

	@Test
	void 보기를_끄면_신청_마감된_모임을_신청_마감으로_표시한다() throws Exception {
		Place place = fixtures.place();
		Meeting meeting = fixtures.meeting(fixtures.member(), (m) -> m.place(place));
		clock.set(meeting.getCancelDeadlineAt());

		this.mockMvc
			.perform(get("/api/places/{placeId}/meetings", place.getId()).param("applicableOnly", "false")
				.with(auth.as(fixtures.member())))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data[0].applicationClosed").value(true));
		this.mockMvc.perform(get("/api/places/{placeId}/meetings", place.getId()).with(auth.as(fixtures.member())))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data", hasSize(0)));
	}

	@Test
	void 없는_장소면_404_PLACE_NOT_FOUND() throws Exception {
		Place place = fixtures.place();

		this.mockMvc
			.perform(get("/api/places/{placeId}/meetings", place.getId() + 1000).with(auth.as(fixtures.member())))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("PLACE_NOT_FOUND"));
	}

	@Test
	void 원본에서_사라져_숨긴_장소면_404_PLACE_NOT_FOUND() throws Exception {
		Place place = fixtures.place();
		fixtures.meeting(fixtures.member(), (m) -> m.place(place));
		this.jdbcTemplate.update("update place set active = false where id = ?", place.getId());

		this.mockMvc.perform(get("/api/places/{placeId}/meetings", place.getId()).with(auth.as(fixtures.member())))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("PLACE_NOT_FOUND"));
	}

	@Test
	void 페이지_크기가_100을_넘으면_400_VALIDATION_FAILED() throws Exception {
		this.mockMvc
			.perform(get("/api/places/{placeId}/meetings", fixtures.place().getId()).param("size", "101")
				.with(auth.as(fixtures.member())))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"));
	}

	@Test
	void 로그인하지_않으면_401() throws Exception {
		this.mockMvc.perform(get("/api/places/{placeId}/meetings", fixtures.place().getId()))
			.andExpect(status().isUnauthorized());
	}

}
