package com.mapmeet.api.domain.meeting.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.Participation;
import com.mapmeet.api.domain.meeting.domain.ParticipationStatus;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.support.IntegrationTestSupport;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 방장이 거절하는 동안 신청자의 다른 요청과 서로 기다리지 않는지 본다. 참가 행을 잠시 잡아 두어 늘 같은 순서로 부딪히게 한다
 */
class ParticipationRejectLockTest extends IntegrationTestSupport {

	/** 앞 요청이 잠금을 쥐고 멈출 때까지 기다리는 시간. 잠금 대기 한도(3초)보다 짧아야 한다 */
	private static final long SETTLE_MILLIS = 1000;

	@Autowired
	JdbcTemplate jdbcTemplate;

	@Autowired
	PlatformTransactionManager transactionManager;

	@Test
	void 두_방장이_서로의_신청을_동시에_거절하면_둘_다_된다() throws Exception {
		Member one = fixtures.member();
		Member other = fixtures.member();
		Meeting meetingOfOne = fixtures.meeting(one);
		Meeting meetingOfOther = fixtures.meeting(other);
		Participation otherToOne = fixtures.requested(meetingOfOne, other);
		Participation oneToOther = fixtures.requested(meetingOfOther, one);

		List<MockHttpServletResponse> responses = sendWhileHolding(List.of(otherToOne, oneToOther), List
			.of(rejectRequest(meetingOfOne, one, otherToOne), rejectRequest(meetingOfOther, other, oneToOther)));

		assertThat(responses).extracting(MockHttpServletResponse::getStatus).containsExactly(204, 204);
		assertThat(statusOf(otherToOne)).isEqualTo(ParticipationStatus.REJECTED);
		assertThat(statusOf(oneToOther)).isEqualTo(ParticipationStatus.REJECTED);
	}

	/** 어느 쪽이 먼저일지는 DB가 정한다. 교착으로 실패(REQUEST_IN_PROGRESS)하지 않고, 진 쪽은 이미 바뀐 신청이라고 알아야 한다 */
	@Test
	void 방장의_거절과_신청자의_취소가_겹치면_하나만_되고_교착이_나지_않는다() throws Exception {
		Member host = fixtures.member();
		Member applicant = fixtures.member();
		Meeting meeting = fixtures.meeting(host);
		Participation pending = fixtures.requested(meeting, applicant);

		List<MockHttpServletResponse> responses = sendWhileHolding(List.of(pending), List.of(
				rejectRequest(meeting, host, pending),
				post("/api/meetings/{meetingId}/participations/me/cancel", meeting.getId()).with(auth.as(applicant))));

		if (statusOf(pending) == ParticipationStatus.REJECTED) {
			assertThat(responses).extracting(MockHttpServletResponse::getStatus).containsExactly(204, 404);
		}
		else {
			assertThat(statusOf(pending)).isEqualTo(ParticipationStatus.CANCELED);
			assertThat(responses).extracting(MockHttpServletResponse::getStatus).containsExactly(409, 204);
			assertThat(responses.get(0).getContentAsString()).contains("PARTICIPATION_NOT_PENDING");
		}
	}

	/** 참가 행을 잡은 채 요청을 차례로 보내고, 모두 잠금을 쥐고 멈춘 뒤 놓는다 */
	private List<MockHttpServletResponse> sendWhileHolding(List<Participation> held,
			List<MockHttpServletRequestBuilder> requests) throws Exception {
		ExecutorService executor = Executors.newFixedThreadPool(requests.size());
		try {
			List<Future<MockHttpServletResponse>> futures = new ArrayList<>();
			new TransactionTemplate(this.transactionManager).executeWithoutResult((status) -> {
				for (Participation participation : held) {
					this.jdbcTemplate.queryForObject("select id from participation where id = ? for update", Long.class,
							participation.getId());
				}

				for (MockHttpServletRequestBuilder request : requests) {
					futures.add(executor.submit(() -> this.mockMvc.perform(request).andReturn().getResponse()));
					settle();
				}
			});

			List<MockHttpServletResponse> responses = new ArrayList<>();
			for (Future<MockHttpServletResponse> future : futures) {
				responses.add(future.get(60, TimeUnit.SECONDS));
			}

			return responses;
		}
		finally {
			executor.shutdownNow();
		}
	}

	private static void settle() {
		try {
			Thread.sleep(SETTLE_MILLIS);
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
		}
	}

	private ParticipationStatus statusOf(Participation participation) {
		return fixtures.find(Participation.class, participation.getId()).getStatus();
	}

	private MockHttpServletRequestBuilder rejectRequest(Meeting meeting, Member host, Participation participation) {
		return post("/api/meetings/{meetingId}/participations/{participationId}/reject", meeting.getId(),
				participation.getId())
			.with(auth.as(host));
	}

}
