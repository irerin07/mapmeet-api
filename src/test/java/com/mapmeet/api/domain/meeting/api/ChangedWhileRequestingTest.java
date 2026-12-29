package com.mapmeet.api.domain.meeting.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** 잠그지 않고 확인한 뒤 저장하기까지 다른 요청이 상태를 바꿨을 때, 먼저 끝난 결과를 지키고 이유를 알리는지 본다 */
class ChangedWhileRequestingTest extends IntegrationTestSupport {

	@Autowired
	JdbcTemplate jdbcTemplate;

	@Autowired
	PlatformTransactionManager transactionManager;

	private Member host;

	private Member applicant;

	private Meeting meeting;

	@BeforeEach
	void openMeeting() {
		this.host = fixtures.member();
		this.applicant = fixtures.member();
		this.meeting = fixtures.meeting(this.host);
	}

	@Test
	void 종료하는_사이_자동_종료됐으면_409이고_먼저_끝낸_시각이_남는다() throws Exception {
		LocalDateTime endedAt = this.meeting.getCheckinEndAt();
		clock.set(endedAt.plusMinutes(5));

		MockHttpServletResponse response = sendDuring(
				() -> this.jdbcTemplate.update("update meeting set status = 'ENDED', ended_at = ? where id = ?",
						endedAt, this.meeting.getId()),
				post("/api/meetings/{meetingId}/end", this.meeting.getId()).with(auth.as(this.host)), () -> {
				});

		assertThat(response.getStatus()).isEqualTo(409);
		assertThat(errorCodeOf(response)).isEqualTo("MEETING_NOT_ACTIVE");
		assertThat(fixtures.find(Meeting.class, this.meeting.getId()).getEndedAt()).isEqualTo(endedAt);
	}

	@Test
	void 거절하는_사이_신청자가_취소했으면_409이고_취소로_남는다() throws Exception {
		Participation pending = fixtures.requested(this.meeting, this.applicant);

		MockHttpServletResponse response = sendDuring(() -> cancel(pending),
				post("/api/meetings/{meetingId}/participations/{participationId}/reject", this.meeting.getId(),
						pending.getId())
					.with(auth.as(this.host)),
				() -> {
				});

		assertThat(response.getStatus()).isEqualTo(409);
		assertThat(errorCodeOf(response)).isEqualTo("PARTICIPATION_NOT_PENDING");
		assertThat(fixtures.find(Participation.class, pending.getId()).getStatus())
			.isEqualTo(ParticipationStatus.CANCELED);
	}

	/** 앞선 신청이 아직 저장되는 중이라 보이지 않다가, 저장되자마자 거절됐다. 거절은 모임을 잠그지 않아 신청 도중에 끼어들 수 있다 */
	@Test
	void 신청하는_사이_먼저_낸_신청이_거절됐으면_다시_신청할_수_없다() throws Exception {
		MockHttpServletResponse response = sendDuring(this::insertRequested,
				post("/api/meetings/{meetingId}/participations", this.meeting.getId()).with(auth.as(this.applicant)),
				() -> this.jdbcTemplate.update(
						"update participation set status = 'REJECTED', decided_at = ? where meeting_id = ? and member_id = ?",
						clock.now(), this.meeting.getId(), this.applicant.getId()));

		assertThat(response.getStatus()).isEqualTo(409);
		assertThat(errorCodeOf(response)).isEqualTo("REAPPLY_REJECTED");
		assertThat(this.jdbcTemplate.queryForList(
				"select status from participation where meeting_id = ? and member_id = ?", String.class,
				this.meeting.getId(), this.applicant.getId()))
			.containsExactly("REJECTED");
	}

	/** 승인된 참가를 다른 기기에서 취소하고 다시 신청한 직후다. 자리는 이미 비웠으므로 신청만 취소하고 인원은 그대로 둔다 */
	@Test
	void 참가를_취소하는_사이_취소하고_다시_신청했으면_새_신청을_취소하고_인원은_줄이지_않는다() throws Exception {
		Participation approved = fixtures.approved(this.meeting, this.applicant);
		fixtures.approved(this.meeting, fixtures.member());

		MockHttpServletResponse response = sendDuring(() -> {
			this.jdbcTemplate.update("update meeting set approved_count = approved_count - 1 where id = ?",
					this.meeting.getId());
			cancel(approved);
			insertRequested();
		}, post("/api/meetings/{meetingId}/participations/me/cancel", this.meeting.getId())
			.with(auth.as(this.applicant)), () -> {
			});

		assertThat(response.getStatus()).isEqualTo(204);
		assertThat(this.jdbcTemplate.queryForList(
				"select status from participation where meeting_id = ? and member_id = ?", String.class,
				this.meeting.getId(), this.applicant.getId()))
			.containsExactly("CANCELED", "CANCELED");
		assertThat(fixtures.find(Meeting.class, this.meeting.getId()).getApprovedCount()).isEqualTo(2);
	}

	/** 다른 트랜잭션이 상태를 바꾸고 커밋하기 전에 요청을 보낸다. 요청이 기다리는 동안 beforeCommit을 하고 커밋한다 */
	private MockHttpServletResponse sendDuring(Runnable change, MockHttpServletRequestBuilder request,
			Runnable beforeCommit) throws Exception {
		CompletableFuture<MockHttpServletResponse> response = new TransactionTemplate(this.transactionManager)
			.execute((status) -> {
				change.run();
				CompletableFuture<MockHttpServletResponse> sent = CompletableFuture.supplyAsync(() -> send(request));
				settle();
				assertThat(sent.isDone()).isFalse();
				beforeCommit.run();

				return sent;
			});

		return response.get(30, TimeUnit.SECONDS);
	}

	private void cancel(Participation participation) {
		this.jdbcTemplate.update("update participation set status = 'CANCELED', canceled_at = ? where id = ?",
				clock.now(), participation.getId());
	}

	private void insertRequested() {
		this.jdbcTemplate.update(
				"insert into participation (meeting_id, member_id, role, status) values (?, ?, 'PARTICIPANT', 'REQUESTED')",
				this.meeting.getId(), this.applicant.getId());
	}

	private MockHttpServletResponse send(MockHttpServletRequestBuilder request) {
		try {
			return this.mockMvc.perform(request).andReturn().getResponse();
		}
		catch (Exception ex) {
			throw new IllegalStateException(ex);
		}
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
