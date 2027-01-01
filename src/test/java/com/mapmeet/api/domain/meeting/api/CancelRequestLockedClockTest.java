package com.mapmeet.api.domain.meeting.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.time.LocalDateTime;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;

import com.jayway.jsonpath.JsonPath;
import com.mapmeet.api.domain.meeting.domain.CancelRequest;
import com.mapmeet.api.domain.meeting.domain.CancelRequestStatus;
import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.MeetingStatus;
import com.mapmeet.api.domain.meeting.repository.CancelRequestRepository;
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

/** 모임 잠금을 기다리는 사이 시간이 다 되면, 요청을 받은 시각이 아니라 잠근 뒤의 시각으로 판단한다 */
class CancelRequestLockedClockTest extends IntegrationTestSupport {

	@Autowired
	CancelRequestRepository cancelRequestRepository;

	@Autowired
	JdbcTemplate jdbcTemplate;

	@Autowired
	PlatformTransactionManager transactionManager;

	private Member host;

	private Meeting meeting;

	private Member participant;

	@BeforeEach
	void openMeeting() {
		this.host = fixtures.member();
		this.meeting = fixtures.meeting(this.host);
		this.participant = fixtures.member();
		fixtures.approved(this.meeting, this.participant);
	}

	@Test
	void 기다리는_사이_집합_시각이_되면_취소를_요청할_수_없다() throws Exception {
		clock.set(this.meeting.getMeetAt().minusSeconds(1));

		MockHttpServletResponse response = sendWhileLocked(
				post("/api/meetings/{meetingId}/cancel-requests", this.meeting.getId()).with(auth.as(this.host))
					.contentType(MediaType.APPLICATION_JSON)
					.content("{\"reason\": \"개인 사정\"}"),
				this.meeting.getMeetAt());

		assertRefused(response, "CANCEL_REQUEST_TOO_LATE");
		assertThat(this.cancelRequestRepository.existsPending(this.meeting.getId())).isFalse();
	}

	@Test
	void 기다리는_사이_시간이_다_된_요청에는_투표할_수_없다() throws Exception {
		CancelRequest request = this.cancelRequestRepository
			.save(CancelRequest.open(fixtures.find(Meeting.class, this.meeting.getId()), "개인 사정", clock.now()));
		clock.set(request.getExpiresAt().minusSeconds(1));

		MockHttpServletResponse response = sendWhileLocked(
				post("/api/meetings/{meetingId}/cancel-requests/{cancelRequestId}/votes", this.meeting.getId(),
						request.getId())
					.with(auth.as(this.participant))
					.contentType(MediaType.APPLICATION_JSON)
					.content("{\"agree\": true}"),
				request.getExpiresAt());

		assertRefused(response, "CANCEL_REQUEST_CLOSED");
		assertThat(fixtures.find(CancelRequest.class, request.getId()).getStatus())
			.isEqualTo(CancelRequestStatus.PENDING);
		assertThat(fixtures.find(Meeting.class, this.meeting.getId()).getStatus()).isEqualTo(MeetingStatus.RECRUITING);
	}

	/** 모임을 잡아 두어 요청을 기다리게 하고, 그사이 시계를 옮긴 뒤 놓는다 */
	private MockHttpServletResponse sendWhileLocked(MockHttpServletRequestBuilder request, LocalDateTime then)
			throws Exception {
		CompletableFuture<MockHttpServletResponse> response = new TransactionTemplate(this.transactionManager)
			.execute((status) -> {
				this.jdbcTemplate.queryForObject("select id from meeting where id = ? for update", Long.class,
						this.meeting.getId());
				CompletableFuture<MockHttpServletResponse> waiting = CompletableFuture.supplyAsync(() -> send(request));
				LockSupport.parkNanos(TimeUnit.SECONDS.toNanos(1));
				assertThat(waiting).isNotDone();
				clock.set(then);

				return waiting;
			});

		return response.get(20, TimeUnit.SECONDS);
	}

	private MockHttpServletResponse send(MockHttpServletRequestBuilder request) {
		try {
			return this.mockMvc.perform(request).andReturn().getResponse();
		}
		catch (Exception ex) {
			throw new IllegalStateException(ex);
		}
	}

	private static void assertRefused(MockHttpServletResponse response, String code) throws Exception {
		assertThat(response.getStatus()).isEqualTo(409);
		assertThat(JsonPath.<String>read(response.getContentAsString(), "$.error.code")).isEqualTo(code);
	}

}
