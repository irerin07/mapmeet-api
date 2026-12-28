package com.mapmeet.api.domain.meeting.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.time.LocalDateTime;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import com.jayway.jsonpath.JsonPath;
import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.MeetingStatus;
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

/** 신청 마감이 지났는데 자동 거절 작업이 아직 돌지 않은 모임의 취소. 마감 뒤에는 방장이 거절할 수 없으므로 취소를 막으면 안 된다 */
class MeetingCancelOverdueTest extends IntegrationTestSupport {

	@Autowired
	JdbcTemplate jdbcTemplate;

	@Autowired
	PlatformTransactionManager transactionManager;

	private Member host;

	private Meeting meeting;

	private Member applicant;

	private Participation overdue;

	@BeforeEach
	void closeApplicationsWithOneLeft() {
		this.host = fixtures.member();
		this.meeting = fixtures.meeting(this.host);
		this.applicant = fixtures.member();
		this.overdue = fixtures.requested(this.meeting, this.applicant);
		clock.set(this.meeting.getCancelDeadlineAt());
	}

	@Test
	void 마감이_지난_대기_신청은_자동_거절하고_취소한다() {
		MockHttpServletResponse response = cancel();

		assertThat(response.getStatus()).isEqualTo(204);
		assertThat(statusOfMeeting()).isEqualTo(MeetingStatus.CANCELED);
		Participation rejected = fixtures.find(Participation.class, this.overdue.getId());
		assertThat(rejected.getStatus()).isEqualTo(ParticipationStatus.REJECTED);
		assertThat(rejected.isAutoRejected()).isTrue();
	}

	@Test
	void 방장이_아니면_403이고_남은_신청을_거절하지_않는다() {
		MockHttpServletResponse response = cancelAs(fixtures.member());

		assertThat(response.getStatus()).isEqualTo(403);
		assertThat(fixtures.find(Participation.class, this.overdue.getId()).getStatus())
			.isEqualTo(ParticipationStatus.REQUESTED);
	}

	/** 종료된 모임에는 대기 신청이 남을 수 있고, 그 방장은 탈퇴할 수 있다. 액세스 토큰은 탈퇴한 뒤에도 만료까지 남는다 */
	@Test
	void 탈퇴한_방장의_남은_토큰이면_401이고_남은_신청을_거절하지_않는다() {
		this.jdbcTemplate.update("update meeting set status = 'ENDED', ended_at = ? where id = ?",
				LocalDateTime.now(clock), this.meeting.getId());
		this.jdbcTemplate.update("call withdraw_member(?, ?)", this.host.getId(), LocalDateTime.now(clock));

		MockHttpServletResponse response = cancel();

		assertThat(response.getStatus()).isEqualTo(401);
		assertThat(fixtures.find(Participation.class, this.overdue.getId()).getStatus())
			.isEqualTo(ParticipationStatus.REQUESTED);
	}

	/** 탈퇴와 신청이 겹쳐 남은 신청이다 (V18부터는 새로 생기지 않는다). 거절하지 못하면 방장이 모임을 영영 취소할 수 없다 */
	@Test
	void 탈퇴한_회원의_대기_신청도_자동_거절하고_취소한다() {
		Member withdrawn = fixtures.member();
		this.jdbcTemplate.update("call withdraw_member(?, ?)", withdrawn.getId(), LocalDateTime.now(clock));
		Participation left = fixtures.requested(this.meeting, withdrawn);

		MockHttpServletResponse response = cancel();

		assertThat(response.getStatus()).isEqualTo(204);
		assertThat(fixtures.find(Participation.class, left.getId()).isAutoRejected()).isTrue();
	}

	/** 신청이 대기로 남은 채 취소되면 그 회원이 탈퇴할 수 있고, 자동 거절 작업이 1분마다 실패한다 */
	@Test
	void 신청자의_다른_요청_때문에_거절하지_못했으면_취소하지_않고_409_REQUEST_IN_PROGRESS() throws Exception {
		MockHttpServletResponse response = new TransactionTemplate(this.transactionManager).execute((status) -> {
			this.jdbcTemplate.queryForObject("select id from member where id = ? for update", Long.class,
					this.applicant.getId());

			return CompletableFuture.supplyAsync(this::cancel).orTimeout(60, TimeUnit.SECONDS).join();
		});

		assertThat(response.getStatus()).isEqualTo(409);
		assertThat(JsonPath.<String>read(response.getContentAsString(), "$.error.code"))
			.isEqualTo("REQUEST_IN_PROGRESS");
		assertThat(statusOfMeeting()).isEqualTo(MeetingStatus.RECRUITING);
	}

	/** 마감 1초 전에 보낸 취소가 방장의 다른 요청을 기다리는 사이 마감이 지난다. 이미 거절할 수 없는 신청을 거절하라고 안내하면 안 된다 */
	@Test
	void 잠금을_기다리다_신청_마감이_지나면_409_REQUEST_IN_PROGRESS() throws Exception {
		LocalDateTime deadline = this.meeting.getCancelDeadlineAt();
		clock.set(deadline.minusSeconds(1));

		CompletableFuture<MockHttpServletResponse> response = new TransactionTemplate(this.transactionManager)
			.execute((status) -> {
				this.jdbcTemplate.queryForObject("select id from member where id = ? for update", Long.class,
						this.host.getId());
				CompletableFuture<MockHttpServletResponse> sent = CompletableFuture.supplyAsync(this::cancel);
				settle();
				clock.set(deadline);

				return sent;
			});

		assertThat(JsonPath.<String>read(response.get(60, TimeUnit.SECONDS).getContentAsString(), "$.error.code"))
			.isEqualTo("REQUEST_IN_PROGRESS");
		assertThat(statusOfMeeting()).isEqualTo(MeetingStatus.RECRUITING);
	}

	/** 회원 → 모임 순서가 뒤집히면 같은 방장의 다른 요청과 서로 기다린다 */
	@Test
	void 방장의_회원_행을_기다리는_동안_모임을_잠그지_않는다() throws Exception {
		CompletableFuture<MockHttpServletResponse> response = new TransactionTemplate(this.transactionManager)
			.execute((status) -> {
				this.jdbcTemplate.queryForObject("select id from member where id = ? for update", Long.class,
						this.host.getId());
				CompletableFuture<MockHttpServletResponse> sent = CompletableFuture.supplyAsync(this::cancel);
				settle();
				this.jdbcTemplate.queryForObject("select id from meeting where id = ? for update nowait", Long.class,
						this.meeting.getId());

				return sent;
			});

		assertThat(response.get(60, TimeUnit.SECONDS).getStatus()).isEqualTo(204);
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

	private MockHttpServletResponse cancel() {
		return cancelAs(this.host);
	}

	private MockHttpServletResponse cancelAs(Member member) {
		try {
			return this.mockMvc
				.perform(post("/api/meetings/{meetingId}/cancel", this.meeting.getId()).with(auth.as(member)))
				.andReturn()
				.getResponse();
		}
		catch (Exception ex) {
			throw new IllegalStateException(ex);
		}
	}

	private MeetingStatus statusOfMeeting() {
		return fixtures.find(Meeting.class, this.meeting.getId()).getStatus();
	}

}
