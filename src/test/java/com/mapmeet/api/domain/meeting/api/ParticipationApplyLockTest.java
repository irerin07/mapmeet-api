package com.mapmeet.api.domain.meeting.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.time.LocalDateTime;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import com.jayway.jsonpath.JsonPath;
import com.mapmeet.api.domain.meeting.domain.JoinType;
import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.Participation;
import com.mapmeet.api.domain.meeting.domain.ParticipationStatus;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.support.IntegrationTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** 신청이 기다려야 할 때(모임이나 회원이 바뀌는 중)만 기다리고, 기다린 뒤에는 바뀐 값으로 판단하는지 본다 */
class ParticipationApplyLockTest extends IntegrationTestSupport {

	@Autowired
	JdbcTemplate jdbcTemplate;

	@Autowired
	PlatformTransactionManager transactionManager;

	private Member applicant;

	private Meeting meeting;

	@BeforeEach
	void openMeeting() {
		this.applicant = fixtures.member();
		this.meeting = fixtures.meeting(fixtures.member());
	}

	/** 승인제 신청은 모임을 바꾸지 않으므로 모임이 그대로인지만 지키면 된다 */
	@Test
	void 승인제_모임의_신청자끼리는_서로_기다리지_않는다() throws Exception {
		MockHttpServletResponse response = applyDuring(() -> this.jdbcTemplate
			.queryForObject("select id from meeting where id = ? for share", Long.class, this.meeting.getId()), true);

		assertThat(response.getStatus()).isEqualTo(201);
	}

	@Test
	void 같은_회원이_다른_모임에_신청하는_중이어도_기다리지_않는다() throws Exception {
		MockHttpServletResponse response = applyDuring(() -> this.jdbcTemplate
			.queryForObject("select id from member where id = ? for share", Long.class, this.applicant.getId()), true);

		assertThat(response.getStatus()).isEqualTo(201);
	}

	@Test
	void 탈퇴가_먼저_시작됐으면_끝나길_기다렸다가_401이고_신청이_남지_않는다() throws Exception {
		MockHttpServletResponse response = applyDuring(() -> withdrawMember(this.applicant.getId()), false);

		assertThat(response.getStatus()).isEqualTo(401);
		assertThat(applicationCount()).isZero();
	}

	/** 취소는 모임을 잠근 뒤 위반을 기록하며 회원 행을 확인한다. 신청이 회원부터 잠그면 서로 기다린다 */
	@Test
	void 늦은_취소와_같은_회원의_신청이_겹쳐도_교착이_나지_않는다() throws Exception {
		Meeting instant = fixtures.meeting(fixtures.member(), (builder) -> builder.joinType(JoinType.INSTANT));
		Participation approved = fixtures.approved(instant, this.applicant);
		clock.set(instant.getCancelDeadlineAt());

		CompletableFuture<MockHttpServletResponse> cancel = new CompletableFuture<>();
		CompletableFuture<MockHttpServletResponse> apply = inTransaction(() -> {
			this.jdbcTemplate.queryForObject("select id from participation where id = ? for update", Long.class,
					approved.getId());
			CompletableFuture.supplyAsync(() -> send("/api/meetings/{meetingId}/participations/me/cancel", instant))
				.thenAccept(cancel::complete);
			settle();
			CompletableFuture<MockHttpServletResponse> sent = CompletableFuture
				.supplyAsync(() -> send("/api/meetings/{meetingId}/participations", instant));
			settle();

			return sent;
		});

		assertThat(cancel.get(30, TimeUnit.SECONDS).getStatus()).isEqualTo(204);
		assertThat(errorCodeOf(apply.get(30, TimeUnit.SECONDS))).isIn("ALREADY_APPLIED", "APPLICATION_CLOSED");
	}

	@Test
	void 기다리는_사이_이_회원의_신청이_거절됐으면_다시_신청할_수_없다() throws Exception {
		MockHttpServletResponse response = applyDuring(() -> {
			lockMeeting();
			this.jdbcTemplate.update("""
					insert into participation (meeting_id, member_id, role, status, decided_at)
					values (?, ?, 'PARTICIPANT', 'REJECTED', ?)
					""", this.meeting.getId(), this.applicant.getId(), LocalDateTime.now(clock));
		}, false);

		assertThat(errorCodeOf(response)).isEqualTo("REAPPLY_REJECTED");
		assertThat(applicationCount()).isEqualTo(1);
	}

	@Test
	void 기다리는_사이_바로_입장으로_바뀌면_자리를_차지하고_들어간다() throws Exception {
		MockHttpServletResponse response = applyDuring(() -> this.jdbcTemplate
			.update("update meeting set join_type = 'INSTANT' where id = ?", this.meeting.getId()), false);

		assertThat(response.getStatus()).isEqualTo(201);
		assertThat(statusOfApplication()).isEqualTo(ParticipationStatus.APPROVED.name());
		assertThat(fixtures.find(Meeting.class, this.meeting.getId()).getApprovedCount()).isEqualTo(2);
	}

	@Test
	void 기다리는_사이_승인제로_바뀌면_자리를_차지하지_않고_승인을_기다린다() throws Exception {
		this.jdbcTemplate.update("update meeting set join_type = 'INSTANT' where id = ?", this.meeting.getId());

		MockHttpServletResponse response = applyDuring(() -> this.jdbcTemplate
			.update("update meeting set join_type = 'APPROVAL' where id = ?", this.meeting.getId()), false);

		assertThat(response.getStatus()).isEqualTo(201);
		assertThat(statusOfApplication()).isEqualTo(ParticipationStatus.REQUESTED.name());
		assertThat(fixtures.find(Meeting.class, this.meeting.getId()).getApprovedCount()).isEqualTo(1);
	}

	@Test
	void 기다리는_사이_참가_조건이_바뀌면_바뀐_조건으로_거부한다() throws Exception {
		MockHttpServletResponse response = applyDuring(() -> this.jdbcTemplate
			.update("update meeting set gender_condition = 'FEMALE' where id = ?", this.meeting.getId()), false);

		assertThat(errorCodeOf(response)).isEqualTo("PARTICIPATION_CONDITION_NOT_MET");
		assertThat(applicationCount()).isZero();
	}

	@Test
	void 기다리는_사이_영구_정지되면_403이고_신청이_남지_않는다() throws Exception {
		MockHttpServletResponse response = applyDuring(() -> this.jdbcTemplate
			.update("update member set status = 'BANNED' where id = ?", this.applicant.getId()), false);

		assertThat(errorCodeOf(response)).isEqualTo("BANNED_MEMBER");
		assertThat(applicationCount()).isZero();
	}

	/** 다른 트랜잭션이 끝나기 전에 신청한다. finishesInside면 그 트랜잭션이 끝나기 전에 신청이 끝나야 한다 */
	private MockHttpServletResponse applyDuring(Runnable other, boolean finishesInside) throws Exception {
		CompletableFuture<MockHttpServletResponse> response = inTransaction(() -> {
			other.run();
			CompletableFuture<MockHttpServletResponse> sent = CompletableFuture
				.supplyAsync(() -> send("/api/meetings/{meetingId}/participations", this.meeting));
			if (finishesInside) {
				sent.orTimeout(30, TimeUnit.SECONDS).join();
			}
			else {
				settle();
				assertThat(sent.isDone()).isFalse();
			}

			return sent;
		});

		return response.get(30, TimeUnit.SECONDS);
	}

	private <T> T inTransaction(Supplier<T> action) {
		return new TransactionTemplate(this.transactionManager).execute((status) -> action.get());
	}

	private MockHttpServletResponse send(String url, Meeting target) {
		try {
			return this.mockMvc.perform(post(url, target.getId()).with(auth.as(this.applicant)))
				.andReturn()
				.getResponse();
		}
		catch (Exception ex) {
			throw new IllegalStateException(ex);
		}
	}

	private void lockMeeting() {
		this.jdbcTemplate.queryForObject("select id from meeting where id = ? for update", Long.class,
				this.meeting.getId());
	}

	private int applicationCount() {
		return this.jdbcTemplate.queryForObject(
				"select count(*) from participation where meeting_id = ? and member_id = ?", Integer.class,
				this.meeting.getId(), this.applicant.getId());
	}

	private String statusOfApplication() {
		return this.jdbcTemplate.queryForObject(
				"select status from participation where meeting_id = ? and member_id = ?", String.class,
				this.meeting.getId(), this.applicant.getId());
	}

	private static String errorCodeOf(MockHttpServletResponse response) throws Exception {
		return JsonPath.read(response.getContentAsString(), "$.error.code");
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

}
