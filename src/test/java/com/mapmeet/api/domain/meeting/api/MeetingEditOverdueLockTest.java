package com.mapmeet.api.domain.meeting.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import java.time.LocalDateTime;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import com.jayway.jsonpath.JsonPath;
import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.Participation;
import com.mapmeet.api.domain.meeting.domain.ParticipationStatus;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.support.IntegrationTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** 신청자의 다른 요청이 회원 행을 잡고 있어, 모임을 고치기 전에 마감 지난 신청을 자동 거절하지 못한 경우 */
class MeetingEditOverdueLockTest extends IntegrationTestSupport {

	@Autowired
	JdbcTemplate jdbcTemplate;

	@Autowired
	PlatformTransactionManager transactionManager;

	private Member host;

	private Meeting meeting;

	private Member busy;

	private Participation overdue;

	@BeforeEach
	void closeApplicationsWithOneLeft() {
		this.host = fixtures.member();
		this.meeting = fixtures.meeting(this.host);
		this.busy = fixtures.member();
		this.overdue = fixtures.requested(this.meeting, this.busy);
		clock.set(this.meeting.getCancelDeadlineAt());
	}

	@Test
	void 일정을_바꾸면_신청이_되살아나므로_바꾸지_않고_409_REQUEST_IN_PROGRESS() throws Exception {
		MockHttpServletResponse response = editWhileApplicantIsBusy(this.meeting.getMeetAt().plusDays(1));

		assertThat(response.getStatus()).isEqualTo(409);
		assertThat(JsonPath.<String>read(response.getContentAsString(), "$.error.code"))
			.isEqualTo("REQUEST_IN_PROGRESS");
		assertThat(fixtures.find(Meeting.class, this.meeting.getId()).getMeetAt()).isEqualTo(this.meeting.getMeetAt());
		assertThat(statusOf(this.overdue)).isEqualTo(ParticipationStatus.REQUESTED);
	}

	@Test
	void 일정을_그대로_두면_신청이_되살아나지_않으므로_수정한다() throws Exception {
		MockHttpServletResponse response = editWhileApplicantIsBusy(this.meeting.getMeetAt());

		assertThat(response.getStatus()).isEqualTo(204);
		assertThat(fixtures.find(Meeting.class, this.meeting.getId()).getDescription()).isEqualTo("바뀐 설명");
	}

	/** 신청마다 3초씩 기다리면 방장의 요청이 신청 수만큼 길어진다 */
	@Test
	void 하나를_거절하지_못하면_나머지는_시도하지_않는다() throws Exception {
		Participation next = fixtures.requested(this.meeting, fixtures.member());

		editWhileApplicantIsBusy(this.meeting.getMeetAt());

		assertThat(statusOf(next)).isEqualTo(ParticipationStatus.REQUESTED);
	}

	/** 마감 1초 전에 보낸 수정이 방장의 다른 요청을 기다리는 사이 마감이 지난다 */
	@Test
	void 잠금을_기다리다_신청_마감이_지나도_일정을_바꾸지_않고_409_REQUEST_IN_PROGRESS() throws Exception {
		LocalDateTime deadline = this.meeting.getCancelDeadlineAt();
		clock.set(deadline.minusSeconds(1));

		CompletableFuture<MockHttpServletResponse> response = new TransactionTemplate(this.transactionManager)
			.execute((status) -> {
				this.jdbcTemplate.queryForObject("select id from member where id = ? for update", Long.class,
						this.host.getId());
				CompletableFuture<MockHttpServletResponse> sent = CompletableFuture
					.supplyAsync(() -> edit(this.meeting.getMeetAt().plusDays(1)));
				settle();
				clock.set(deadline);

				return sent;
			});

		assertThat(response.get(60, TimeUnit.SECONDS).getStatus()).isEqualTo(409);
		assertThat(fixtures.find(Meeting.class, this.meeting.getId()).getMeetAt()).isEqualTo(this.meeting.getMeetAt());
	}

	/** 요청이 잠금 앞에서 멈출 때까지 기다린다. 잠금 대기 한도(3초)보다 짧아야 한다 */
	private static void settle() {
		try {
			Thread.sleep(1000);
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
		}
	}

	private MockHttpServletResponse editWhileApplicantIsBusy(LocalDateTime meetAt) {
		return new TransactionTemplate(this.transactionManager).execute((status) -> {
			this.jdbcTemplate.queryForObject("select id from member where id = ? for update", Long.class,
					this.busy.getId());

			return CompletableFuture.supplyAsync(() -> edit(meetAt)).orTimeout(60, TimeUnit.SECONDS).join();
		});
	}

	private MockHttpServletResponse edit(LocalDateTime meetAt) {
		try {
			return this.mockMvc.perform(put("/api/meetings/{meetingId}", this.meeting.getId()).with(auth.as(this.host))
				.contentType(MediaType.APPLICATION_JSON)
				.content(
						"""
								{"placeId": %d, "categoryId": %d, "title": "테스트 모임", "description": "바뀐 설명",
								 "meetAt": "%s", "capacity": 4, "joinType": "APPROVAL", "genderCondition": "ANY",
								 "ageBands": [], "deadlineHoursBefore": 2, "checkinStartMinutesBefore": 20, "checkinEndMinutesAfter": 40}"""
							.formatted(this.meeting.getPlace().getId(), this.meeting.getCategory().getId(), meetAt)))
				.andReturn()
				.getResponse();
		}
		catch (Exception ex) {
			throw new IllegalStateException(ex);
		}
	}

	private ParticipationStatus statusOf(Participation participation) {
		return fixtures.find(Participation.class, participation.getId()).getStatus();
	}

}
