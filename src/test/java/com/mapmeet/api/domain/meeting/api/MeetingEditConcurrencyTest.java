package com.mapmeet.api.domain.meeting.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import com.jayway.jsonpath.JsonPath;
import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.support.IntegrationTestSupport;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 수정하는 사이 참가 승인이 커밋돼도, 옛 승인 인원을 보고 판단하거나 승인 인원을 옛 값으로 덮어쓰면 안 된다. 끼어드는 순간을 정확히 맞추려고 승인 API
 * 대신 조건부 UPDATE를 직접 보낸다.
 */
class MeetingEditConcurrencyTest extends IntegrationTestSupport {

	@Autowired
	JdbcTemplate jdbcTemplate;

	@Autowired
	PlatformTransactionManager transactionManager;

	@Test
	void 승인이_진행_중이면_기다렸다가_승인된_참가자가_있는_모임으로_판단한다() throws Exception {
		Member host = fixtures.member();
		Meeting meeting = fixtures.meeting(host);
		String body = bodyWithNewTitle(meeting);
		ExecutorService executor = Executors.newSingleThreadExecutor();
		try {
			Future<MockHttpServletResponse> response = new TransactionTemplate(this.transactionManager)
				.execute((status) -> {
					this.jdbcTemplate.update("update meeting set approved_count = approved_count + 1 where id = ?",
							meeting.getId());
					Future<MockHttpServletResponse> editing = executor.submit(() -> edit(host, meeting, body));
					assertStillWaiting(editing);
					return editing;
				});

			MockHttpServletResponse edited = response.get(30, TimeUnit.SECONDS);
			assertThat(edited.getStatus()).isEqualTo(409);
			assertThat(JsonPath.<String>read(edited.getContentAsString(), "$.error.code"))
				.isEqualTo("MEETING_HAS_PARTICIPANTS");
		}
		finally {
			executor.shutdownNow();
		}

		Meeting result = fixtures.find(Meeting.class, meeting.getId());
		assertThat(result.getApprovedCount()).isEqualTo(2);
		assertThat(result.getTitle()).isEqualTo("테스트 모임");
	}

	/** 수정 요청이 모임 행에서 막힐 시간을 준다 */
	private static void assertStillWaiting(Future<?> editing) {
		try {
			Thread.sleep(1000);
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
		}

		assertThat(editing.isDone()).isFalse();
	}

	private MockHttpServletResponse edit(Member host, Meeting meeting, String body) throws Exception {
		return this.mockMvc
			.perform(put("/api/meetings/{meetingId}", meeting.getId()).with(auth.as(host))
				.contentType(MediaType.APPLICATION_JSON)
				.content(body))
			.andReturn()
			.getResponse();
	}

	private static String bodyWithNewTitle(Meeting meeting) {
		return """
				{"placeId": %d, "categoryId": %d, "title": "점심 모임", "description": "테스트 모임 설명",
				 "meetAt": "%s", "capacity": 4, "joinType": "APPROVAL", "genderCondition": "ANY",
				 "ageBands": [], "deadlineHoursBefore": 2, "checkinStartMinutesBefore": 20, "checkinEndMinutesAfter": 40}"""
			.formatted(meeting.getPlace().getId(), meeting.getCategory().getId(), meeting.getMeetAt());
	}

}
