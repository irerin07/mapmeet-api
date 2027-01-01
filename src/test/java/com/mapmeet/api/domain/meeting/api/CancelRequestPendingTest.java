package com.mapmeet.api.domain.meeting.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;

import com.mapmeet.api.domain.meeting.domain.CancelRequest;
import com.mapmeet.api.domain.meeting.domain.CancelTally;
import com.mapmeet.api.domain.meeting.domain.JoinType;
import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.Participation;
import com.mapmeet.api.domain.meeting.domain.ParticipationStatus;
import com.mapmeet.api.domain.meeting.repository.CancelRequestRepository;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.support.IntegrationTestSupport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** 취소 요청이 진행되는 동안의 신청·승인·거절. 곧 없어질 수 있는 모임에 사람을 들이지 않는다 (2027-01-01 결정) */
class CancelRequestPendingTest extends IntegrationTestSupport {

	@Autowired
	CancelRequestRepository cancelRequestRepository;

	@Autowired
	JdbcTemplate jdbcTemplate;

	@Autowired
	PlatformTransactionManager transactionManager;

	@ParameterizedTest
	@EnumSource(JoinType.class)
	void 취소_요청_중에는_신청할_수_없고_거절된_뒤에는_할_수_있다(JoinType joinType) throws Exception {
		Meeting meeting = withParticipant(fixtures.member(), joinType);
		CancelRequest request = open(meeting);
		Member applicant = fixtures.member();

		apply(applicant, meeting).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("CANCEL_REQUEST_IN_PROGRESS"));
		assertThat(this.jdbcTemplate.queryForObject("select count(*) from participation where member_id = ?",
				Integer.class, applicant.getId()))
			.isZero();

		reject(request);
		apply(applicant, meeting).andExpect(status().isCreated());
	}

	/** 취소 요청이 끝나도 신청할 수 없는 모임이면, 기다리라고 하지 않고 그 이유를 알린다 */
	@Test
	void 취소_요청이_끝나도_신청할_수_없는_모임이면_그_이유를_먼저_알린다() throws Exception {
		Meeting closed = withParticipant(fixtures.member(), JoinType.APPROVAL);
		Meeting hidden = withParticipant(fixtures.member(), JoinType.APPROVAL);
		open(closed);
		open(hidden);
		this.jdbcTemplate.update("update place set active = false where id = ?", hidden.getPlace().getId());

		apply(fixtures.member(), hidden).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("MEETING_PLACE_HIDDEN"));

		clock.set(closed.getCancelDeadlineAt());
		apply(fixtures.member(), closed).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("APPLICATION_CLOSED"));
	}

	@Test
	void 취소_요청_중에는_승인할_수_없고_거절된_뒤에는_할_수_있다() throws Exception {
		Member host = fixtures.member();
		Meeting meeting = withParticipant(host, JoinType.APPROVAL);
		Participation waiting = fixtures.requested(meeting, fixtures.member());
		CancelRequest request = open(meeting);

		decide(host, waiting, "approve").andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("CANCEL_REQUEST_IN_PROGRESS"));
		assertThat(statusOf(waiting)).isEqualTo(ParticipationStatus.REQUESTED);
		assertThat(fixtures.find(Meeting.class, meeting.getId()).getApprovedCount()).isEqualTo(2);

		reject(request);
		decide(host, waiting, "approve").andExpect(status().isNoContent());
	}

	@Test
	void 취소_요청_중에도_신청을_거절할_수_있다() throws Exception {
		Member host = fixtures.member();
		Meeting meeting = withParticipant(host, JoinType.APPROVAL);
		Participation waiting = fixtures.requested(meeting, fixtures.member());
		open(meeting);

		decide(host, waiting, "reject").andExpect(status().isNoContent());

		assertThat(statusOf(waiting)).isEqualTo(ParticipationStatus.REJECTED);
	}

	/** 먼저 확인할 때는 요청이 없었어도, 모임을 기다린 뒤에는 새로 생긴 요청을 본다 */
	@Test
	void 취소_요청이_저장되는_사이_들어온_신청과_승인도_막는다() throws Exception {
		Member host = fixtures.member();
		Meeting meeting = withParticipant(host, JoinType.APPROVAL);
		Participation waiting = fixtures.requested(meeting, fixtures.member());
		Member applicant = fixtures.member();
		ExecutorService executor = Executors.newFixedThreadPool(2);

		try {
			List<Future<ResultActions>> late = new ArrayList<>();
			new TransactionTemplate(this.transactionManager).executeWithoutResult((status) -> {
				this.jdbcTemplate.queryForObject("select id from meeting where id = ? for update", Long.class,
						meeting.getId());
				open(meeting);
				late.add(executor.submit(() -> apply(applicant, meeting)));
				late.add(executor.submit(() -> decide(host, waiting, "approve")));
				// 둘 다 모임 잠금 앞에서 기다리게 한다
				LockSupport.parkNanos(TimeUnit.SECONDS.toNanos(1));
				assertThat(late).noneMatch(Future::isDone);
			});

			for (Future<ResultActions> response : late) {
				response.get(20, TimeUnit.SECONDS)
					.andExpect(status().isConflict())
					.andExpect(jsonPath("$.error.code").value("CANCEL_REQUEST_IN_PROGRESS"));
			}
		}
		finally {
			executor.shutdownNow();
		}

		assertThat(statusOf(waiting)).isEqualTo(ParticipationStatus.REQUESTED);
	}

	private Meeting withParticipant(Member host, JoinType joinType) {
		Meeting meeting = fixtures.meeting(host, (builder) -> builder.joinType(joinType));
		fixtures.approved(meeting, fixtures.member());

		return fixtures.find(Meeting.class, meeting.getId());
	}

	private CancelRequest open(Meeting meeting) {
		return this.cancelRequestRepository.save(CancelRequest.open(meeting, "개인 사정", clock.now()));
	}

	private void reject(CancelRequest request) {
		request.settle(new CancelTally(1, 0, 1), clock.now());
		this.cancelRequestRepository.save(request);
	}

	private ParticipationStatus statusOf(Participation participation) {
		return fixtures.find(Participation.class, participation.getId()).getStatus();
	}

	private ResultActions apply(Member member, Meeting meeting) throws Exception {
		return this.mockMvc
			.perform(post("/api/meetings/{meetingId}/participations", meeting.getId()).with(auth.as(member)));
	}

	private ResultActions decide(Member host, Participation participation, String decision) throws Exception {
		return this.mockMvc.perform(post("/api/meetings/{meetingId}/participations/{participationId}/" + decision,
				participation.getMeeting().getId(), participation.getId())
			.with(auth.as(host)));
	}

}
