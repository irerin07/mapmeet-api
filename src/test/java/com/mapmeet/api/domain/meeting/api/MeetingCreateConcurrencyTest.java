package com.mapmeet.api.domain.meeting.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.io.UnsupportedEncodingException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import com.jayway.jsonpath.JsonPath;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.support.IntegrationTestSupport;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;

/**
 * 같은 회원의 개설 요청이 동시에 들어와도 3개 제한과 멱등키가 지켜져야 한다. 진행 중 모임 3개 제한은 개수를 세고 나서 저장하므로, 같은 회원의 요청이
 * 동시에 들어와도 개수를 센 결과가 겹치지 않아야 한다. 서비스는 방장 회원 행을 잠근 뒤 센다.
 */
class MeetingCreateConcurrencyTest extends IntegrationTestSupport {

	private static final int REQUESTS = 5;

	@Autowired
	JdbcTemplate jdbcTemplate;

	@Test
	void 진행_중_모임이_2개인_회원이_동시에_5개를_열면_1개만_생긴다() throws Exception {
		Member host = fixtures.member();
		fixtures.meeting(host);
		fixtures.meeting(host);

		List<MockHttpServletResponse> responses = sendAtOnce(host, () -> UUID.randomUUID().toString());

		assertThat(responses).filteredOn((response) -> response.getStatus() == 201).hasSize(1);
		assertThat(responses).filteredOn((response) -> response.getStatus() == 409).hasSize(REQUESTS - 1);
		assertThat(meetingCountOf(host)).isEqualTo(3);
	}

	@Test
	void 같은_멱등키로_동시에_5번_보내면_모임은_1개이고_모두_같은_모임_ID를_받는다() throws Exception {
		Member host = fixtures.member();
		String key = UUID.randomUUID().toString();

		List<MockHttpServletResponse> responses = sendAtOnce(host, () -> key);

		assertThat(responses).extracting(MockHttpServletResponse::getStatus).containsOnly(201);
		assertThat(responses).extracting(MeetingCreateConcurrencyTest::meetingIdOf)
			.hasSize(REQUESTS)
			.containsOnly(this.jdbcTemplate.queryForObject("select id from meeting where host_id = ?", Long.class,
					host.getId()));
		assertThat(meetingCountOf(host)).isEqualTo(1);
	}

	private long meetingCountOf(Member host) {
		return this.jdbcTemplate.queryForObject("select count(*) from meeting where host_id = ?", Long.class,
				host.getId());
	}

	private static Long meetingIdOf(MockHttpServletResponse response) {
		try {
			return ((Number) JsonPath.read(response.getContentAsString(), "$.data.meetingId")).longValue();
		}
		catch (UnsupportedEncodingException ex) {
			throw new IllegalStateException(ex);
		}
	}

	/** 여러 스레드가 같은 순간에 개설 요청을 보낸다. 키는 요청마다 keys에서 받는다 */
	private List<MockHttpServletResponse> sendAtOnce(Member host, Supplier<String> keys) throws Exception {
		String body = """
				{"placeId": %d, "categoryId": %d, "title": "저녁 모임", "description": "같이 저녁 먹어요",
				 "meetAt": "2027-01-10T19:00:00", "capacity": 4, "joinType": "APPROVAL", "genderCondition": "ANY",
				 "ageBands": [], "deadlineHoursBefore": 2, "checkinStartMinutesBefore": 20, "checkinEndMinutesAfter": 40}"""
			.formatted(fixtures.place().getId(), fixtures.category("FOOD").getId());
		CountDownLatch ready = new CountDownLatch(REQUESTS);
		CountDownLatch start = new CountDownLatch(1);
		ExecutorService executor = Executors.newFixedThreadPool(REQUESTS);
		try {
			List<Future<MockHttpServletResponse>> futures = new ArrayList<>();
			for (int i = 0; i < REQUESTS; i++) {
				String key = keys.get();
				futures.add(executor.submit(() -> {
					ready.countDown();
					start.await();
					return this.mockMvc
						.perform(post("/api/meetings").with(auth.as(host))
							.header("Idempotency-Key", key)
							.contentType(MediaType.APPLICATION_JSON)
							.content(body))
						.andReturn()
						.getResponse();
				}));
			}

			ready.await(10, TimeUnit.SECONDS);
			start.countDown();

			List<MockHttpServletResponse> responses = new ArrayList<>();
			for (Future<MockHttpServletResponse> future : futures) {
				responses.add(future.get(30, TimeUnit.SECONDS));
			}

			return responses;
		}
		finally {
			executor.shutdownNow();
		}
	}

}
