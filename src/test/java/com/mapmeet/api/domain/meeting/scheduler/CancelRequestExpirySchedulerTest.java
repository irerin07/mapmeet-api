package com.mapmeet.api.domain.meeting.scheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.LockSupport;

import com.mapmeet.api.domain.meeting.domain.CancelRequest;
import com.mapmeet.api.domain.meeting.domain.CancelRequestStatus;
import com.mapmeet.api.domain.meeting.domain.CancelType;
import com.mapmeet.api.domain.meeting.domain.CancelVote;
import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.MeetingStatus;
import com.mapmeet.api.domain.meeting.repository.CancelRequestRepository;
import com.mapmeet.api.domain.meeting.repository.CancelVoteRepository;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.support.IntegrationTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** 시간이 다 된 취소 요청을 끝내는 주기 작업과, 작업이 돌기 전에 들어온 요청. 누가 먼저여도 결과가 같아야 한다 */
class CancelRequestExpirySchedulerTest extends IntegrationTestSupport {

	@Autowired
	CancelRequestExpiryScheduler scheduler;

	@Autowired
	CancelRequestRepository cancelRequestRepository;

	@Autowired
	CancelVoteRepository cancelVoteRepository;

	@Autowired
	JdbcTemplate jdbcTemplate;

	@Autowired
	PlatformTransactionManager transactionManager;

	private Member host;

	private Meeting meeting;

	private Member first;

	private Member second;

	@BeforeEach
	void openMeeting() {
		this.host = fixtures.member();
		this.meeting = fixtures.meeting(this.host);
		this.first = fixtures.member();
		this.second = fixtures.member();
		fixtures.approved(this.meeting, this.first);
		fixtures.approved(this.meeting, this.second);
	}

	@Test
	void 아무도_응답하지_않고_2시간이_되면_취소되고_시간이_남은_요청은_그대로다() {
		CancelRequest request = openAt(clock.now());
		Meeting other = fixtures.meeting(fixtures.member());
		fixtures.approved(other, fixtures.member());
		CancelRequest notYet = open(other, clock.now().plusSeconds(1));

		clock.set(request.getExpiresAt());
		this.scheduler.closeExpiredCancelRequests();

		assertThat(statusOf(request)).isEqualTo(CancelRequestStatus.APPROVED);
		assertThat(reloaded(this.meeting).getStatus()).isEqualTo(MeetingStatus.CANCELED);
		assertThat(reloaded(this.meeting).getCancelType()).isEqualTo(CancelType.AGREED);
		assertThat(statusOf(notYet)).isEqualTo(CancelRequestStatus.PENDING);
		assertThat(reloaded(other).getStatus()).isEqualTo(MeetingStatus.RECRUITING);
	}

	@Test
	void 집합_시각까지_결론이_안_나면_거절되고_모임은_그대로다() {
		CancelRequest request = openAt(this.meeting.getMeetAt().minusHours(1));

		clock.set(this.meeting.getMeetAt());
		this.scheduler.closeExpiredCancelRequests();

		assertThat(statusOf(request)).isEqualTo(CancelRequestStatus.REJECTED);
		assertThat(reloaded(this.meeting).getStatus()).isEqualTo(MeetingStatus.RECRUITING);
	}

	@Test
	void 작업이_밀린_사이_모임이_종료됐으면_요청만_거절로_닫는다() throws Exception {
		CancelRequest request = openAt(clock.now());
		clock.set(this.meeting.getCheckinEndAt());
		this.mockMvc.perform(post("/api/meetings/{meetingId}/end", this.meeting.getId()).with(auth.as(this.host)))
			.andExpect(status().isNoContent());

		this.scheduler.closeExpiredCancelRequests();

		assertThat(statusOf(request)).isEqualTo(CancelRequestStatus.REJECTED);
		assertThat(reloaded(this.meeting).getStatus()).isEqualTo(MeetingStatus.ENDED);
	}

	@Test
	void 다른_요청이_잡고_있는_모임은_다음_실행으로_미루고_나머지는_끝낸다() {
		CancelRequest busy = openAt(clock.now());
		Meeting other = fixtures.meeting(fixtures.member());
		fixtures.approved(other, fixtures.member());
		CancelRequest next = open(other, clock.now());
		clock.set(busy.getExpiresAt());

		new TransactionTemplate(this.transactionManager).executeWithoutResult((status) -> {
			this.jdbcTemplate.queryForObject("select id from meeting where id = ? for update", Long.class,
					this.meeting.getId());
			Thread job = new Thread(this.scheduler::closeExpiredCancelRequests);
			job.start();
			join(job);
		});

		assertThat(statusOf(busy)).isEqualTo(CancelRequestStatus.PENDING);
		assertThat(statusOf(next)).isEqualTo(CancelRequestStatus.APPROVED);

		releaseLock();
		this.scheduler.closeExpiredCancelRequests();
		assertThat(statusOf(busy)).isEqualTo(CancelRequestStatus.APPROVED);
	}

	@Test
	void 작업이_잠금을_기다리는_사이_집합_시각이_되면_거절된다() {
		CancelRequest request = openAt(this.meeting.getMeetAt().minusHours(2).minusMinutes(10));
		clock.set(request.getExpiresAt());

		startsWhileWaiting(this.scheduler::closeExpiredCancelRequests);

		assertThat(statusOf(request)).isEqualTo(CancelRequestStatus.REJECTED);
		assertThat(reloaded(this.meeting).getStatus()).isEqualTo(MeetingStatus.RECRUITING);
	}

	@Test
	void 방장의_재요청이_잠금을_기다리는_사이_집합_시각이_되면_앞_요청은_거절된다() {
		CancelRequest request = openAt(this.meeting.getMeetAt().minusHours(2).minusMinutes(10));
		clock.set(request.getExpiresAt());
		AtomicReference<MvcResult> response = new AtomicReference<>();

		startsWhileWaiting(() -> response.set(requestAgainQuietly()));

		assertThat(statusOf(request)).isEqualTo(CancelRequestStatus.REJECTED);
		assertThat(reloaded(this.meeting).getStatus()).isEqualTo(MeetingStatus.RECRUITING);
		assertThat(response.get().getResponse().getStatus()).isEqualTo(409);
	}

	/** 반대한 사람이 시간이 다 된 뒤 나가서 거절될 요청을 승인으로 바꾸지 못한다 */
	@Test
	void 작업이_돌기_전에_반대한_참가자가_나가도_요청은_거절된다() throws Exception {
		CancelRequest request = openAt(clock.now());
		this.cancelVoteRepository.save(new CancelVote(request, this.first, false));
		clock.set(request.getExpiresAt());

		leave(this.first).andExpect(status().isNoContent());

		assertThat(statusOf(request)).isEqualTo(CancelRequestStatus.REJECTED);
		assertThat(reloaded(this.meeting).getStatus()).isEqualTo(MeetingStatus.RECRUITING);
		assertThat(reloaded(this.meeting).getApprovedCount()).isEqualTo(2);
	}

	@Test
	void 작업이_돌기_전에_나가려_했는데_이미_동의로_끝날_요청이면_모임이_취소된_것으로_답한다() throws Exception {
		CancelRequest request = openAt(clock.now());
		clock.set(request.getExpiresAt());

		leave(this.first).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("MEETING_NOT_ACTIVE"));

		assertThat(statusOf(request)).isEqualTo(CancelRequestStatus.APPROVED);
		assertThat(reloaded(this.meeting).getStatus()).isEqualTo(MeetingStatus.CANCELED);
		assertThat(reloaded(this.meeting).getApprovedCount()).isEqualTo(3);
	}

	@Test
	void 작업이_돌기_전에_방장이_다시_요청하면_앞_요청을_거절로_끝내고_새로_받는다() throws Exception {
		CancelRequest request = openAt(clock.now());
		this.cancelVoteRepository.save(new CancelVote(request, this.first, false));
		clock.set(request.getExpiresAt());

		requestAgain(this.host).andExpect(status().isCreated());

		assertThat(statusOf(request)).isEqualTo(CancelRequestStatus.REJECTED);
		assertThat(this.cancelRequestRepository.existsPending(this.meeting.getId())).isTrue();
	}

	/** 방장이 아닌 사람의 요청은 거부될 뿐 아무것도 바꾸지 않는다 */
	@Test
	void 방장이_아닌_회원이_다시_요청하면_403이고_앞_요청을_끝내지_않는다() throws Exception {
		CancelRequest request = openAt(clock.now());
		clock.set(request.getExpiresAt());

		requestAgain(this.first).andExpect(status().isForbidden());

		assertThat(statusOf(request)).isEqualTo(CancelRequestStatus.PENDING);
	}

	private CancelRequest openAt(LocalDateTime now) {
		return open(this.meeting, now);
	}

	private CancelRequest open(Meeting target, LocalDateTime now) {
		return this.cancelRequestRepository.save(CancelRequest.open(reloaded(target), "개인 사정", now));
	}

	private Meeting reloaded(Meeting target) {
		return fixtures.find(Meeting.class, target.getId());
	}

	private CancelRequestStatus statusOf(CancelRequest request) {
		return fixtures.find(CancelRequest.class, request.getId()).getStatus();
	}

	private ResultActions leave(Member member) throws Exception {
		return this.mockMvc.perform(
				post("/api/meetings/{meetingId}/participations/me/cancel", this.meeting.getId()).with(auth.as(member)));
	}

	private ResultActions requestAgain(Member member) throws Exception {
		return this.mockMvc
			.perform(post("/api/meetings/{meetingId}/cancel-requests", this.meeting.getId()).with(auth.as(member))
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"reason\": \"다시 부탁드려요\"}"));
	}

	/** 모임을 잡아 두어 action을 기다리게 하고, 그사이 집합 시각이 되게 한다 */
	private void startsWhileWaiting(Runnable action) {
		Thread waiting = new Thread(action);
		new TransactionTemplate(this.transactionManager).executeWithoutResult((status) -> {
			this.jdbcTemplate.queryForObject("select id from meeting where id = ? for update", Long.class,
					this.meeting.getId());
			waiting.start();
			LockSupport.parkNanos(TimeUnit.SECONDS.toNanos(1));
			assertThat(waiting.isAlive()).isTrue();
			clock.set(this.meeting.getMeetAt());
		});
		join(waiting);
	}

	private MvcResult requestAgainQuietly() {
		try {
			return requestAgain(this.host).andReturn();
		}
		catch (Exception ex) {
			throw new IllegalStateException(ex);
		}
	}

	/** lockAtLeastFor 동안 쥐고 있는 잠금을 풀어 다음 실행을 흉내 낸다 */
	private void releaseLock() {
		this.jdbcTemplate.update("update shedlock set lock_until = locked_at");
	}

	private static void join(Thread job) {
		try {
			job.join(20_000);
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
		}
	}

}
