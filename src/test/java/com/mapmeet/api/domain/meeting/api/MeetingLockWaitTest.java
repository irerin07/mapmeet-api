package com.mapmeet.api.domain.meeting.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import com.jayway.jsonpath.JsonPath;
import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.Participation;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.support.IntegrationTestSupport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** 인기 모임에 요청이 몰려도 모임 행을 오래 기다리며 DB 연결을 쥐고 있지 않게, 3초까지만 기다리고 다시 시도하라고 알린다 */
class MeetingLockWaitTest extends IntegrationTestSupport {

	@Autowired
	JdbcTemplate jdbcTemplate;

	@Autowired
	PlatformTransactionManager transactionManager;

	private final CountDownLatch release = new CountDownLatch(1);

	private final ExecutorService holder = Executors.newSingleThreadExecutor();

	private Member host;

	private Meeting meeting;

	private Participation waiting;

	private Member participant;

	/** 다른 트랜잭션이 모임 행을 잡고 놓지 않는다 */
	@BeforeEach
	void holdMeetingRow() throws Exception {
		this.host = fixtures.member();
		this.meeting = fixtures.meeting(this.host);
		this.waiting = fixtures.requested(this.meeting, fixtures.member());
		this.participant = fixtures.member();
		fixtures.approved(this.meeting, this.participant);
		CountDownLatch locked = new CountDownLatch(1);
		this.holder.submit(() -> new TransactionTemplate(this.transactionManager).executeWithoutResult((status) -> {
			this.jdbcTemplate.queryForObject("select id from meeting where id = ? for update", Long.class,
					this.meeting.getId());
			locked.countDown();
			awaitQuietly(this.release);
		}));

		assertThat(locked.await(10, TimeUnit.SECONDS)).isTrue();
	}

	@AfterEach
	void releaseMeetingRow() throws Exception {
		this.release.countDown();
		this.holder.shutdown();
		this.holder.awaitTermination(10, TimeUnit.SECONDS);
	}

	@Test
	void 신청은_3초까지만_기다리고_409_REQUEST_IN_PROGRESS() throws Exception {
		assertGivesUpSoon(post("/api/meetings/{meetingId}/participations", this.meeting.getId())
			.with(auth.as(fixtures.member())));
	}

	@Test
	void 승인도_3초까지만_기다리고_409_REQUEST_IN_PROGRESS() throws Exception {
		assertGivesUpSoon(post("/api/meetings/{meetingId}/participations/{participationId}/approve",
				this.meeting.getId(), this.waiting.getId())
			.with(auth.as(this.host)));
	}

	/** 거절은 신청 하나의 상태만 바꾸고 모임의 자리를 건드리지 않는다 */
	@Test
	void 거절은_모임이_잠겨_있어도_기다리지_않는다() throws Exception {
		assertSucceeds(post("/api/meetings/{meetingId}/participations/{participationId}/reject", this.meeting.getId(),
				this.waiting.getId())
			.with(auth.as(this.host)));
	}

	@Test
	void 승인_대기_신청의_취소는_모임이_잠겨_있어도_기다리지_않는다() throws Exception {
		assertSucceeds(post("/api/meetings/{meetingId}/participations/me/cancel", this.meeting.getId())
			.with(auth.as(this.waiting.getMember())));
	}

	/** 승인된 참가를 취소하면 모임의 자리를 비우므로 모임을 기다린다 */
	@Test
	void 승인된_참가의_취소도_3초까지만_기다리고_409_REQUEST_IN_PROGRESS() throws Exception {
		assertGivesUpSoon(post("/api/meetings/{meetingId}/participations/me/cancel", this.meeting.getId())
			.with(auth.as(this.participant)));
	}

	@Test
	void 취소_요청도_3초까지만_기다리고_409_REQUEST_IN_PROGRESS() throws Exception {
		assertGivesUpSoon(
				post("/api/meetings/{meetingId}/cancel-requests", this.meeting.getId()).with(auth.as(this.host))
					.contentType(MediaType.APPLICATION_JSON)
					.content("{\"reason\": \"개인 사정\"}"));
	}

	@Test
	void 취소_요청의_투표도_3초까지만_기다리고_409_REQUEST_IN_PROGRESS() throws Exception {
		assertGivesUpSoon(
				post("/api/meetings/{meetingId}/cancel-requests/{cancelRequestId}/votes", this.meeting.getId(), 1)
					.with(auth.as(this.participant))
					.contentType(MediaType.APPLICATION_JSON)
					.content("{\"agree\": true}"));
	}

	@Test
	void 모임_수정도_3초까지만_기다리고_409_REQUEST_IN_PROGRESS() throws Exception {
		assertGivesUpSoon(put("/api/meetings/{meetingId}", this.meeting.getId()).with(auth.as(this.host))
			.contentType(MediaType.APPLICATION_JSON)
			.content(
					"""
							{"placeId": %d, "categoryId": %d, "title": "점심 모임", "description": "테스트 모임 설명",
							 "meetAt": "%s", "capacity": 4, "joinType": "APPROVAL", "genderCondition": "ANY",
							 "ageBands": [], "deadlineHoursBefore": 2, "checkinStartMinutesBefore": 20, "checkinEndMinutesAfter": 40}"""
						.formatted(this.meeting.getPlace().getId(), this.meeting.getCategory().getId(),
								this.meeting.getMeetAt())));
	}

	private void assertSucceeds(MockHttpServletRequestBuilder request) throws Exception {
		assertThat(this.mockMvc.perform(request).andReturn().getResponse().getStatus()).isEqualTo(204);
	}

	private void assertGivesUpSoon(MockHttpServletRequestBuilder request) throws Exception {
		long startedAt = System.nanoTime();
		MockHttpServletResponse response = this.mockMvc.perform(request).andReturn().getResponse();
		long elapsedSeconds = TimeUnit.NANOSECONDS.toSeconds(System.nanoTime() - startedAt);

		assertThat(response.getStatus()).isEqualTo(409);
		assertThat(JsonPath.<String>read(response.getContentAsString(), "$.error.code"))
			.isEqualTo("REQUEST_IN_PROGRESS");
		assertThat(elapsedSeconds).isBetween(2L, 10L);
	}

	private static void awaitQuietly(CountDownLatch latch) {
		try {
			latch.await(120, TimeUnit.SECONDS);
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
		}
	}

}
