package com.mapmeet.api.domain.meeting.api;

import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.EnumSet;

import com.mapmeet.api.domain.meeting.domain.AgeBand;
import com.mapmeet.api.domain.meeting.domain.GenderCondition;
import com.mapmeet.api.domain.meeting.domain.JoinType;
import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.domain.place.domain.Place;
import com.mapmeet.api.support.IntegrationTestSupport;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/** 모임 상세 API. 신청 마감 판단의 경계값은 MeetingTest가 맡는다 */
class MeetingDetailApiTest extends IntegrationTestSupport {

	@Autowired
	JdbcTemplate jdbcTemplate;

	@Test
	void 모임_상세를_준다() throws Exception {
		Member host = fixtures.member();
		Place place = fixtures.place(37.5665, 126.9780);
		Meeting meeting = fixtures.meeting(host,
				(m) -> m.place(place)
					.joinType(JoinType.INSTANT)
					.genderCondition(GenderCondition.FEMALE)
					.ageBands(EnumSet.of(AgeBand.THIRTIES, AgeBand.TWENTIES))
					.kakaoMapUrl("https://place.map.kakao.com/123"));

		this.mockMvc.perform(get("/api/meetings/{meetingId}", meeting.getId()).with(auth.as(fixtures.member())))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.meetingId").value(meeting.getId()))
			.andExpect(jsonPath("$.data.title").value("테스트 모임"))
			.andExpect(jsonPath("$.data.description").value("테스트 모임 설명"))
			.andExpect(jsonPath("$.data.category.id").value(meeting.getCategory().getId()))
			.andExpect(jsonPath("$.data.category.code").value("FOOD"))
			.andExpect(jsonPath("$.data.category.name").value("맛집"))
			.andExpect(jsonPath("$.data.place.placeId").value(place.getId()))
			.andExpect(jsonPath("$.data.place.name").value(place.getName()))
			.andExpect(jsonPath("$.data.place.roadAddress").value("서울특별시 중구 세종대로 110"))
			.andExpect(jsonPath("$.data.place.latitude").value(37.5665))
			.andExpect(jsonPath("$.data.place.longitude").value(126.978))
			.andExpect(jsonPath("$.data.host.memberId").value(host.getId()))
			.andExpect(jsonPath("$.data.host.nickname").value(host.getNickname()))
			.andExpect(jsonPath("$.data.host.admin").value(false))
			.andExpect(jsonPath("$.data.meetAt").value(meeting.getMeetAt() + ":00"))
			.andExpect(jsonPath("$.data.capacity").value(4))
			.andExpect(jsonPath("$.data.approvedCount").value(1))
			.andExpect(jsonPath("$.data.joinType").value("INSTANT"))
			.andExpect(jsonPath("$.data.genderCondition").value("FEMALE"))
			.andExpect(jsonPath("$.data.ageBands", contains("TWENTIES", "THIRTIES")))
			.andExpect(jsonPath("$.data.cancelDeadlineAt").value(meeting.getCancelDeadlineAt() + ":00"))
			.andExpect(jsonPath("$.data.checkinStartAt").value(meeting.getCheckinStartAt() + ":00"))
			.andExpect(jsonPath("$.data.checkinEndAt").value(meeting.getCheckinEndAt() + ":00"))
			.andExpect(jsonPath("$.data.status").value("RECRUITING"))
			.andExpect(jsonPath("$.data.applicationClosed").value(false))
			.andExpect(jsonPath("$.data.kakaoMapUrl").value("https://place.map.kakao.com/123"));
	}

	@Test
	void 방장이_운영자면_운영자로_표시한다() throws Exception {
		Meeting meeting = fixtures.meeting(fixtures.admin());

		this.mockMvc.perform(get("/api/meetings/{meetingId}", meeting.getId()).with(auth.as(fixtures.member())))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.host.admin").value(true));
	}

	@Test
	void 신청_마감_시각이_되면_신청_마감으로_표시한다() throws Exception {
		Meeting meeting = fixtures.meeting(fixtures.member());
		clock.set(meeting.getCancelDeadlineAt());

		this.mockMvc.perform(get("/api/meetings/{meetingId}", meeting.getId()).with(auth.as(fixtures.member())))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.applicationClosed").value(true));
	}

	@Test
	void 취소된_모임도_상세는_볼_수_있다() throws Exception {
		Meeting meeting = fixtures.meeting(fixtures.member());
		this.jdbcTemplate.update(
				"update meeting set status = 'CANCELED', cancel_type = 'NO_PARTICIPANTS', canceled_at = ? where id = ?",
				clock.now(), meeting.getId());

		this.mockMvc.perform(get("/api/meetings/{meetingId}", meeting.getId()).with(auth.as(fixtures.member())))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.status").value("CANCELED"));
	}

	@Test
	void 없는_모임이면_404_MEETING_NOT_FOUND() throws Exception {
		Meeting meeting = fixtures.meeting(fixtures.member());

		this.mockMvc.perform(get("/api/meetings/{meetingId}", meeting.getId() + 1000).with(auth.as(fixtures.member())))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("MEETING_NOT_FOUND"));
	}

	@Test
	void 로그인하지_않으면_401() throws Exception {
		this.mockMvc.perform(get("/api/meetings/{meetingId}", fixtures.meeting(fixtures.member()).getId()))
			.andExpect(status().isUnauthorized());
	}

}
