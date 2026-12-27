package com.mapmeet.api.domain.meeting.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.UUID;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.support.IntegrationTestSupport;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;

/**
 * 참가자 없는 모임을 24시간 안에 3번 취소한 방장의 개설 금지. 횟수와 기간의 경계값은
 * RecentCancelsTest·RecentCancelQueryTest가 맡는다
 */
class MeetingCancelRestrictionTest extends IntegrationTestSupport {

	@Autowired
	JdbcTemplate jdbcTemplate;

	@Test
	void 하루에_3번_취소하면_마지막_취소부터_24시간_동안_모임을_열_수_없다() throws Exception {
		Member host = fixtures.member();
		cancelNewMeeting(host);
		clock.set(clock.now().plusHours(1));
		cancelNewMeeting(host);

		assertThat(fixtures.find(Member.class, host.getId()).getCreateRestrictedUntil()).isNull();

		clock.set(clock.now().plusHours(1));
		LocalDateTime lastCanceledAt = clock.now();
		cancelNewMeeting(host);

		create(host).andExpect(status().isForbidden()).andExpect(jsonPath("$.error.code").value("CREATE_RESTRICTED"));
		assertThat(this.jdbcTemplate.queryForObject("select count(*) from sanction", Integer.class)).isZero();

		clock.set(lastCanceledAt.plusHours(24));
		create(host).andExpect(status().isCreated());
	}

	private void cancelNewMeeting(Member host) throws Exception {
		Meeting meeting = fixtures.meeting(host);

		this.mockMvc.perform(post("/api/meetings/{meetingId}/cancel", meeting.getId()).with(auth.as(host)))
			.andExpect(status().isNoContent());
	}

	private ResultActions create(Member host) throws Exception {
		return this.mockMvc.perform(post("/api/meetings").with(auth.as(host))
			.header("Idempotency-Key", UUID.randomUUID().toString())
			.contentType(MediaType.APPLICATION_JSON)
			.content("""
					{"placeId": %d, "categoryId": %d, "title": "새 모임", "description": "설명",
					 "meetAt": "%s", "capacity": 4, "joinType": "APPROVAL", "genderCondition": "ANY",
					 "ageBands": [], "deadlineHoursBefore": 2, "checkinStartMinutesBefore": 20,
					 "checkinEndMinutesAfter": 40}""".formatted(fixtures.place().getId(),
					fixtures.category("FOOD").getId(), clock.now().plusDays(3))));
	}

}
