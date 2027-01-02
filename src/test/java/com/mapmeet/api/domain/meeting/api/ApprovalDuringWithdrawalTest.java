package com.mapmeet.api.domain.meeting.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import com.jayway.jsonpath.JsonPath;
import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.Participation;
import com.mapmeet.api.domain.member.application.WithdrawalCompleteService;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.support.IntegrationTestSupport;
import com.mapmeet.api.support.LockWaits;
import com.mapmeet.api.support.TestFixtures;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** 신청 마감 직전에 온 승인과 마감 직후에 온 탈퇴가 겹친 경우. 탈퇴는 마감이 지난 신청을 막지 않지만, 그 신청이 아직 승인되는 중일 수 있다 */
class ApprovalDuringWithdrawalTest extends IntegrationTestSupport {

	@Autowired
	WithdrawalCompleteService withdrawalCompleteService;

	@Autowired
	JdbcTemplate jdbcTemplate;

	@Autowired
	PlatformTransactionManager transactionManager;

	@Test
	void 승인이_먼저면_탈퇴는_승인이_끝나길_기다렸다가_409이다() throws Exception {
		Member host = this.fixtures.member();
		Member applicant = this.fixtures.member();
		Meeting meeting = this.fixtures.meeting(host);
		Participation application = this.fixtures.requested(meeting, applicant);
		this.clock.set(meeting.getCancelDeadlineAt().minusSeconds(1));

		List<CompletableFuture<MockHttpServletResponse>> sent = new TransactionTemplate(this.transactionManager)
			.execute((status) -> {
				// 승인이 모임을 잠그고 신청자를 확인한 뒤, 신청을 바꾸기 직전에 멈추게 한다
				this.jdbcTemplate.queryForObject("select id from participation where id = ? for update", Long.class,
						application.getId());
				CompletableFuture<MockHttpServletResponse> approval = CompletableFuture
					.supplyAsync(() -> approve(host, application));
				LockWaits.awaitCount("update participation", 1);

				this.clock.set(meeting.getCancelDeadlineAt());
				CompletableFuture<MockHttpServletResponse> withdrawal = CompletableFuture
					.supplyAsync(() -> withdraw(applicant));
				settle();

				return List.of(approval, withdrawal);
			});

		assertThat(sent.get(0).get(30, TimeUnit.SECONDS).getStatus()).isEqualTo(204);
		MockHttpServletResponse withdrawal = sent.get(1).get(30, TimeUnit.SECONDS);
		assertThat(withdrawal.getStatus()).isEqualTo(409);
		assertThat(errorCode(withdrawal)).isEqualTo("WITHDRAW_ACTIVE_MEETING");
		assertThat(this.fixtures.find(Member.class, applicant.getId()).isWithdrawn()).isFalse();
	}

	@Test
	void 탈퇴가_먼저면_승인은_탈퇴가_끝나길_기다렸다가_거부된다() throws Exception {
		Member host = this.fixtures.member();
		Member applicant = this.fixtures.member();
		Meeting meeting = this.fixtures.meeting(host);
		Participation application = this.fixtures.requested(meeting, applicant);
		this.clock.set(meeting.getCancelDeadlineAt());

		CompletableFuture<MockHttpServletResponse> approval = new TransactionTemplate(this.transactionManager)
			.execute((status) -> {
				this.withdrawalCompleteService.withdraw(applicant.getId(), applicant.getPasswordHash());

				// 승인은 마감 전에 도착해 그때 시각으로 판단한다
				this.clock.set(meeting.getCancelDeadlineAt().minusSeconds(1));
				CompletableFuture<MockHttpServletResponse> sent = CompletableFuture
					.supplyAsync(() -> approve(host, application));
				settle();

				return sent;
			});

		assertThat(errorCode(approval.get(30, TimeUnit.SECONDS))).isEqualTo("APPLICANT_NOT_AVAILABLE");
		assertThat(this.fixtures.find(Participation.class, application.getId()).isPending()).isTrue();
	}

	/** 탈퇴가 잠글 모임을 찾을 때는 마감 전이었는데, 회원을 잠그는 사이 방장이 앞당긴 마감이 저장된다. 승인은 그 마감보다 먼저 왔다 */
	@Test
	void 회원을_기다리는_사이_마감이_앞당겨져도_승인된_참가자가_탈퇴하지_않는다() throws Exception {
		Member host = this.fixtures.member();
		Member applicant = this.fixtures.member();
		Meeting meeting = this.fixtures.meeting(host);
		Participation application = this.fixtures.requested(meeting, applicant);
		LocalDateTime earlierDeadline = meeting.getCancelDeadlineAt().minusHours(1);
		this.clock.set(earlierDeadline.minusSeconds(1));

		List<CompletableFuture<MockHttpServletResponse>> sent = new TransactionTemplate(this.transactionManager)
			.execute((status) -> {
				// 승인이 신청자를 확인한 뒤, 신청을 바꾸기 직전에 멈추게 한다
				this.jdbcTemplate.queryForObject("select id from participation where id = ? for update", Long.class,
						application.getId());
				List<CompletableFuture<MockHttpServletResponse>> requests = CompletableFuture
					.supplyAsync(() -> sendWhileMovingDeadline(host, applicant, application, earlierDeadline))
					.join();
				LockWaits.awaitCount("update participation", 1);
				settle();

				return requests;
			});

		assertThat(sent.get(0).get(30, TimeUnit.SECONDS).getStatus()).isEqualTo(204);
		assertThat(sent.get(1).get(30, TimeUnit.SECONDS).getStatus()).isEqualTo(409);
		assertThat(this.fixtures.find(Member.class, applicant.getId()).isWithdrawn()).isFalse();
	}

	@Test
	void 마감을_미루는_수정과_겹친_탈퇴는_기다렸다가_새_마감으로_판단해_409이다() throws Exception {
		Member applicant = this.fixtures.member();
		Meeting meeting = this.fixtures.meeting(this.fixtures.member());
		this.fixtures.requested(meeting, applicant);
		LocalDateTime deadline = meeting.getCancelDeadlineAt();
		this.clock.set(deadline);

		CompletableFuture<MockHttpServletResponse> withdrawal = new TransactionTemplate(this.transactionManager)
			.execute((status) -> {
				moveDeadline(meeting, deadline.plusMinutes(30));
				CompletableFuture<MockHttpServletResponse> sent = CompletableFuture
					.supplyAsync(() -> withdraw(applicant));
				settle();

				return sent;
			});

		assertThat(errorCode(withdrawal.get(30, TimeUnit.SECONDS))).isEqualTo("WITHDRAW_ACTIVE_MEETING");
	}

	/** 마감을 옮기는 트랜잭션이 끝나기 전에 승인은 모임을, 탈퇴는 회원을 기다리게 한다 */
	private List<CompletableFuture<MockHttpServletResponse>> sendWhileMovingDeadline(Member host, Member applicant,
			Participation application, LocalDateTime deadline) {
		return new TransactionTemplate(this.transactionManager).execute((status) -> {
			moveDeadline(application.getMeeting(), deadline);
			this.jdbcTemplate.queryForObject("select id from member where id = ? for update", Long.class,
					applicant.getId());
			CompletableFuture<MockHttpServletResponse> approval = CompletableFuture
				.supplyAsync(() -> approve(host, application));
			LockWaits.awaitCount("select", 1);

			this.clock.set(deadline);
			CompletableFuture<MockHttpServletResponse> withdrawal = CompletableFuture
				.supplyAsync(() -> withdraw(applicant));
			LockWaits.awaitCount("select", 2);

			return List.of(approval, withdrawal);
		});
	}

	private void moveDeadline(Meeting meeting, LocalDateTime deadline) {
		this.jdbcTemplate.update("update meeting set cancel_deadline_at = ? where id = ?", deadline, meeting.getId());
	}

	private MockHttpServletResponse approve(Member host, Participation application) {
		return send(post("/api/meetings/{meetingId}/participations/{participationId}/approve",
				application.getMeeting().getId(), application.getId())
			.with(this.auth.as(host)));
	}

	private MockHttpServletResponse withdraw(Member member) {
		return send(post("/api/me/withdrawal").with(this.auth.as(member))
			.contentType(MediaType.APPLICATION_JSON)
			.content("""
					{"password": "%s"}""".formatted(TestFixtures.RAW_PASSWORD)));
	}

	private MockHttpServletResponse send(MockHttpServletRequestBuilder request) {
		try {
			return this.mockMvc.perform(request).andReturn().getResponse();
		}
		catch (Exception ex) {
			throw new IllegalStateException(ex);
		}
	}

	private static String errorCode(MockHttpServletResponse response) throws Exception {
		String body = response.getContentAsString();
		return body.isEmpty() ? "없음 (" + response.getStatus() + ")" : JsonPath.read(body, "$.error.code");
	}

	/** 뒤에 보낸 요청이 잠금 앞에서 멈추거나, 잠그지 않는다면 끝날 때까지 기다린다 */
	private static void settle() {
		try {
			Thread.sleep(1000);
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
		}
	}

}
