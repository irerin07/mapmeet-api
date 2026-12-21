package com.mapmeet.api.domain.meeting.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.support.IntegrationTestSupport;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * 진행 중 모임 3개 제한은 개수를 세고 나서 저장하므로, 같은 회원의 요청이 동시에 들어와도 개수를 센 결과가 겹치지 않아야 한다. 서비스는 방장 회원 행을
 * 잠근 뒤 센다.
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
		String body = """
				{"placeId": %d, "categoryId": %d, "title": "저녁 모임", "description": "같이 저녁 먹어요",
				 "meetAt": "2027-01-10T19:00:00", "capacity": 4, "joinType": "APPROVAL", "genderCondition": "ANY",
				 "ageBands": [], "deadlineHoursBefore": 2, "checkinStartMinutesBefore": 20, "checkinEndMinutesAfter": 40}"""
			.formatted(fixtures.place().getId(), fixtures.category("FOOD").getId());

		List<Integer> statuses = sendAtOnce(host, body);

		assertThat(statuses).filteredOn((status) -> status == 201).hasSize(1);
		assertThat(statuses).filteredOn((status) -> status == 409).hasSize(REQUESTS - 1);
		assertThat(this.jdbcTemplate.queryForObject("select count(*) from meeting where host_id = ?", Long.class,
				host.getId()))
			.isEqualTo(3);
	}

	private List<Integer> sendAtOnce(Member host, String body) throws Exception {
		CountDownLatch ready = new CountDownLatch(REQUESTS);
		CountDownLatch start = new CountDownLatch(1);
		ExecutorService executor = Executors.newFixedThreadPool(REQUESTS);
		try {
			List<Future<Integer>> futures = new ArrayList<>();
			for (int i = 0; i < REQUESTS; i++) {
				futures.add(executor.submit(() -> {
					ready.countDown();
					start.await();
					return this.mockMvc
						.perform(post("/api/meetings").with(auth.as(host))
							.header("Idempotency-Key", UUID.randomUUID().toString())
							.contentType(MediaType.APPLICATION_JSON)
							.content(body))
						.andReturn()
						.getResponse()
						.getStatus();
				}));
			}

			ready.await(10, TimeUnit.SECONDS);
			start.countDown();

			List<Integer> statuses = new ArrayList<>();
			for (Future<Integer> future : futures) {
				statuses.add(future.get(30, TimeUnit.SECONDS));
			}

			return statuses;
		}
		finally {
			executor.shutdownNow();
		}
	}

}
