package com.mapmeet.api.domain.meeting.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import java.time.LocalDateTime;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import com.jayway.jsonpath.JsonPath;
import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.support.IntegrationTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** 방장이 다른 모임의 시각을 바꾸는 중이라 조회로는 겹침이 보이지 않는 경우. DB 제약이 막고, 화면에는 미리 확인해 막을 때와 같은 오류가 나간다 */
class MeetingScheduleConflictTest extends IntegrationTestSupport {

	@Autowired
	JdbcTemplate jdbcTemplate;

	@Autowired
	PlatformTransactionManager transactionManager;

	private Member host;

	private Meeting moving;

	private LocalDateTime movedTo;

	@BeforeEach
	void openMeeting() {
		this.host = fixtures.member();
		this.moving = fixtures.meeting(this.host);
		this.movedTo = this.moving.getMeetAt().plusDays(1);
	}

	@Test
	void 수정이_겹치면_나중_것은_409_HOST_SCHEDULE_CONFLICT() throws Exception {
		Meeting other = fixtures.meeting(this.host);

		MockHttpServletResponse response = sendWhileMoving(put("/api/meetings/{meetingId}", other.getId()));

		assertConflict(response);
		assertThat(fixtures.find(Meeting.class, other.getId()).getMeetAt()).isEqualTo(other.getMeetAt());
	}

	@Test
	void 수정과_겹친_개설도_409_HOST_SCHEDULE_CONFLICT() throws Exception {
		assertConflict(sendWhileMoving(post("/api/meetings").header("Idempotency-Key", UUID.randomUUID().toString())));
	}

	private MockHttpServletResponse sendWhileMoving(MockHttpServletRequestBuilder request) throws Exception {
		CompletableFuture<MockHttpServletResponse> response = new TransactionTemplate(this.transactionManager)
			.execute((status) -> {
				this.jdbcTemplate.update("""
						update meeting set meet_at = meet_at + interval 1 day,
						    cancel_deadline_at = cancel_deadline_at + interval 1 day,
						    checkin_start_at = checkin_start_at + interval 1 day,
						    checkin_end_at = checkin_end_at + interval 1 day
						where id = ?
						""", this.moving.getId());
				CompletableFuture<MockHttpServletResponse> sent = CompletableFuture.supplyAsync(() -> send(request));
				settle();

				return sent;
			});

		return response.get(30, TimeUnit.SECONDS);
	}

	private MockHttpServletResponse send(MockHttpServletRequestBuilder request) {
		try {
			return this.mockMvc
				.perform(request.with(auth.as(this.host)).contentType(MediaType.APPLICATION_JSON).content(body()))
				.andReturn()
				.getResponse();
		}
		catch (Exception ex) {
			throw new IllegalStateException(ex);
		}
	}

	private String body() {
		return """
				{"placeId": %d, "categoryId": %d, "title": "점심 모임", "description": "테스트 모임 설명",
				 "meetAt": "%s", "capacity": 4, "joinType": "APPROVAL", "genderCondition": "ANY",
				 "ageBands": [], "deadlineHoursBefore": 2, "checkinStartMinutesBefore": 20, "checkinEndMinutesAfter": 40}"""
			.formatted(this.moving.getPlace().getId(), this.moving.getCategory().getId(), this.movedTo);
	}

	private static void assertConflict(MockHttpServletResponse response) throws Exception {
		assertThat(response.getStatus()).isEqualTo(409);
		assertThat(JsonPath.<String>read(response.getContentAsString(), "$.error.code"))
			.isEqualTo("HOST_SCHEDULE_CONFLICT");
	}

	/** 요청이 겹침을 조회로 확인하고 저장하다 멈출 때까지 기다린다 */
	private static void settle() {
		try {
			Thread.sleep(1000);
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
		}
	}

}
