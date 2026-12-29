package com.mapmeet.api.domain.meeting.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.Participation;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.support.IntegrationTestSupport;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** 회원 값을 바꾸지 않고 회원의 여러 행을 세지도 않는 요청은, 같은 회원의 다른 요청이 회원 행을 잡고 있어도 기다리지 않는다 */
class MemberRowBusyTest extends IntegrationTestSupport {

	@Autowired
	JdbcTemplate jdbcTemplate;

	@Autowired
	PlatformTransactionManager transactionManager;

	@Test
	void 승인은_방장의_회원_행을_기다리지_않는다() {
		Member host = fixtures.member();
		Meeting meeting = fixtures.meeting(host);
		Participation pending = fixtures.requested(meeting, fixtures.member());

		assertSucceedsWhileBusy(host, post("/api/meetings/{meetingId}/participations/{participationId}/approve",
				meeting.getId(), pending.getId()));
	}

	@Test
	void 거절은_방장의_회원_행을_기다리지_않는다() {
		Member host = fixtures.member();
		Meeting meeting = fixtures.meeting(host);
		Participation pending = fixtures.requested(meeting, fixtures.member());

		assertSucceedsWhileBusy(host, post("/api/meetings/{meetingId}/participations/{participationId}/reject",
				meeting.getId(), pending.getId()));
	}

	@Test
	void 승인_대기_신청의_취소는_회원_행을_기다리지_않는다() {
		Member applicant = fixtures.member();
		Meeting meeting = fixtures.meeting(fixtures.member());
		fixtures.requested(meeting, applicant);

		assertSucceedsWhileBusy(applicant, post("/api/meetings/{meetingId}/participations/me/cancel", meeting.getId()));
	}

	@Test
	void 승인된_참가의_취소는_회원_행을_기다리지_않는다() {
		Member participant = fixtures.member();
		Meeting meeting = fixtures.meeting(fixtures.member());
		fixtures.approved(meeting, participant);

		assertSucceedsWhileBusy(participant,
				post("/api/meetings/{meetingId}/participations/me/cancel", meeting.getId()));
	}

	@Test
	void 종료는_방장의_회원_행을_기다리지_않는다() {
		Member host = fixtures.member();
		Meeting meeting = fixtures.meeting(host);
		clock.set(meeting.getCheckinEndAt());

		assertSucceedsWhileBusy(host, post("/api/meetings/{meetingId}/end", meeting.getId()));
	}

	@Test
	void 수정은_방장의_회원_행을_기다리지_않는다() {
		Member host = fixtures.member();
		Meeting meeting = fixtures.meeting(host);

		assertSucceedsWhileBusy(host,
				put("/api/meetings/{meetingId}", meeting.getId()).contentType(MediaType.APPLICATION_JSON)
					.content(
							"""
									{"placeId": %d, "categoryId": %d, "title": "점심 모임", "description": "테스트 모임 설명",
									 "meetAt": "%s", "capacity": 4, "joinType": "APPROVAL", "genderCondition": "ANY",
									 "ageBands": [], "deadlineHoursBefore": 2, "checkinStartMinutesBefore": 20, "checkinEndMinutesAfter": 40}"""
								.formatted(meeting.getPlace().getId(), meeting.getCategory().getId(),
										meeting.getMeetAt().plusDays(1))));
	}

	private void assertSucceedsWhileBusy(Member member, MockHttpServletRequestBuilder request) {
		MockHttpServletResponse response = new TransactionTemplate(this.transactionManager).execute((status) -> {
			this.jdbcTemplate.queryForObject("select id from member where id = ? for update", Long.class,
					member.getId());

			return CompletableFuture.supplyAsync(() -> send(request.with(auth.as(member))))
				.orTimeout(30, TimeUnit.SECONDS)
				.join();
		});

		assertThat(response.getStatus()).isEqualTo(204);
	}

	private MockHttpServletResponse send(MockHttpServletRequestBuilder request) {
		try {
			return this.mockMvc.perform(request).andReturn().getResponse();
		}
		catch (Exception ex) {
			throw new IllegalStateException(ex);
		}
	}

}
