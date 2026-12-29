package com.mapmeet.api.domain.meeting.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import com.jayway.jsonpath.JsonPath;
import com.mapmeet.api.domain.meeting.domain.JoinType;
import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.MeetingStatus;
import com.mapmeet.api.domain.meeting.domain.Participation;
import com.mapmeet.api.domain.meeting.domain.ParticipationStatus;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.support.IntegrationTestSupport;
import com.mapmeet.api.support.LockWaits;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** 신청·승인·취소가 같은 순간에 들어와도 정원을 넘지 않고, 승인 인원이 실제 참가자 수와 같으며, 한 회원의 신청은 하나만 남는다 */
class ParticipationConcurrencyTest extends IntegrationTestSupport {

	private static final int REQUESTS = 5;

	@Autowired
	JdbcTemplate jdbcTemplate;

	@Autowired
	PlatformTransactionManager transactionManager;

	@Test
	void 바로_입장_모임의_마지막_한_자리에_5명이_동시에_신청하면_1명만_들어간다() throws Exception {
		Meeting meeting = oneSeatLeft(fixtures.member(), JoinType.INSTANT);
		List<MockHttpServletRequestBuilder> requests = new ArrayList<>();
		for (int i = 0; i < REQUESTS; i++) {
			requests.add(applyRequest(meeting, fixtures.member()));
		}

		List<MockHttpServletResponse> responses = sendAtOnce(requests);

		assertOnlyOneSucceeded(responses, 201, "MEETING_FULL");
		assertSeatsMatchParticipations(meeting);
	}

	@Test
	void 마지막_한_자리에_신청_5건을_동시에_승인하면_1건만_승인된다() throws Exception {
		Member host = fixtures.member();
		Meeting meeting = oneSeatLeft(host, JoinType.APPROVAL);
		List<MockHttpServletRequestBuilder> requests = new ArrayList<>();
		for (int i = 0; i < REQUESTS; i++) {
			requests.add(approveRequest(meeting, host, fixtures.requested(meeting, fixtures.member())));
		}

		List<MockHttpServletResponse> responses = sendAtOnce(requests);

		assertOnlyOneSucceeded(responses, 204, "MEETING_FULL");
		assertSeatsMatchParticipations(meeting);
	}

	@Test
	void 마지막_한_자리에_바로_입장과_승인이_동시에_들어오면_한_명만_들어간다() throws Exception {
		Member host = fixtures.member();
		Meeting meeting = oneSeatLeft(host, JoinType.APPROVAL);
		Participation waiting = fixtures.requested(meeting, fixtures.member());
		this.jdbcTemplate.update("update meeting set join_type = 'INSTANT' where id = ?", meeting.getId());

		List<MockHttpServletResponse> responses = sendAtOnce(
				List.of(approveRequest(meeting, host, waiting), applyRequest(meeting, fixtures.member())));

		assertThat(responses).filteredOn((response) -> response.getStatus() < 300).hasSize(1);
		assertThat(responses).filteredOn((response) -> response.getStatus() >= 300)
			.extracting(ParticipationConcurrencyTest::errorCodeOf)
			.containsExactly("MEETING_FULL");
		assertSeatsMatchParticipations(meeting);
	}

	@Test
	void 같은_회원이_신청_버튼을_5번_연타해도_신청은_1건이고_승인_인원도_1명만_오른다() throws Exception {
		Meeting meeting = fixtures.meeting(fixtures.member(),
				(builder) -> builder.joinType(JoinType.INSTANT).capacity(null));
		Member member = fixtures.member();

		// 요청 빌더는 여러 스레드가 함께 쓰면 헤더가 섞이므로 요청마다 만든다
		List<MockHttpServletRequestBuilder> requests = new ArrayList<>();
		for (int i = 0; i < REQUESTS; i++) {
			requests.add(applyRequest(meeting, member));
		}

		List<MockHttpServletResponse> responses = sendAtOnce(requests);

		assertOnlyOneSucceeded(responses, 201, "ALREADY_APPLIED");
		assertThat(fixtures.find(Meeting.class, meeting.getId()).getApprovedCount()).isEqualTo(2);
	}

	@Test
	void 취소_버튼을_5번_연타해도_승인_인원은_1명만_줄어든다() throws Exception {
		Meeting meeting = fixtures.meeting(fixtures.member(), (builder) -> builder.capacity(4));
		Member member = fixtures.member();
		fixtures.approved(meeting, member);
		fixtures.approved(meeting, fixtures.member());
		fixtures.approved(meeting, fixtures.member());
		List<MockHttpServletRequestBuilder> requests = new ArrayList<>();
		for (int i = 0; i < REQUESTS; i++) {
			requests.add(cancelRequest(meeting, member));
		}

		List<MockHttpServletResponse> responses = sendAtOnce(requests);

		assertOnlyOneSucceeded(responses, 204, "PARTICIPATION_NOT_FOUND");
		Meeting result = fixtures.find(Meeting.class, meeting.getId());
		assertThat(result.getApprovedCount()).isEqualTo(3).isEqualTo(approvedRows(meeting));
		assertThat(result.getStatus()).isEqualTo(MeetingStatus.RECRUITING);
	}

	/** 취소가 먼저면 승인이 실패하고, 승인이 먼저면 승인된 참가를 취소한다. 어느 쪽이든 자리는 남지 않는다 */
	@Test
	void 승인과_취소가_동시에_들어와도_승인_인원이_실제_참가자_수와_같다() throws Exception {
		Member host = fixtures.member();
		Meeting meeting = fixtures.meeting(host);
		Member applicant = fixtures.member();
		Participation waiting = fixtures.requested(meeting, applicant);

		List<MockHttpServletResponse> responses = sendAtOnce(
				List.of(cancelRequest(meeting, applicant), approveRequest(meeting, host, waiting)));

		assertThat(responses.get(0).getStatus()).isEqualTo(204);
		MockHttpServletResponse approval = responses.get(1);
		if (approval.getStatus() != 204) {
			assertThat(errorCodeOf(approval)).isEqualTo("PARTICIPATION_NOT_PENDING");
		}

		assertThat(fixtures.find(Participation.class, waiting.getId()).getStatus())
			.isEqualTo(ParticipationStatus.CANCELED);
		assertThat(fixtures.find(Meeting.class, meeting.getId()).getApprovedCount()).isEqualTo(1)
			.isEqualTo(approvedRows(meeting));
	}

	/** 신청이 먼저면 취소가 거부되고, 취소가 먼저면 신청이 거부된다. 취소된 모임에 신청이나 참가자가 남지 않는다 */
	@ParameterizedTest
	@CsvSource({ "APPROVAL, PENDING_APPLICATIONS_EXIST", "INSTANT, CANCEL_REQUIRES_AGREEMENT" })
	void 신청과_모임_취소가_동시에_들어오면_하나만_된다(JoinType joinType, String cancelFailure) throws Exception {
		for (int i = 0; i < REQUESTS; i++) {
			Member host = fixtures.member();
			Meeting meeting = fixtures.meeting(host, (builder) -> builder.joinType(joinType));

			List<MockHttpServletResponse> responses = sendAtOnce(
					List.of(applyRequest(meeting, fixtures.member()), cancelMeetingRequest(meeting, host)));

			MockHttpServletResponse apply = responses.get(0);
			MockHttpServletResponse cancel = responses.get(1);
			if (cancel.getStatus() == 204) {
				assertThat(errorCodeOf(apply)).isEqualTo("MEETING_NOT_ACTIVE");
			}
			else {
				assertThat(errorCodeOf(cancel)).isEqualTo(cancelFailure);
				assertThat(apply.getStatus()).isEqualTo(201);
			}
		}
	}

	/** 취소한 신청이 있으면 DB가 중복을 확인하며 그 자리를 잠근다. 연타한 요청끼리 서로 기다리면 안 된다 */
	@Test
	void 취소한_모임에_다시_신청을_연타하면_하나만_되고_나머지는_이미_신청한_것으로_답한다() throws Exception {
		int rounds = 10;
		List<String> results = new ArrayList<>();
		for (int i = 0; i < rounds; i++) {
			Member applicant = fixtures.member();
			Meeting meeting = fixtures.meeting(fixtures.member());
			sendAsync(applyRequest(meeting, applicant)).join();
			sendAsync(cancelRequest(meeting, applicant)).join();
			List<MockHttpServletRequestBuilder> requests = new ArrayList<>();
			for (int j = 0; j < REQUESTS; j++) {
				requests.add(applyRequest(meeting, applicant));
			}

			for (MockHttpServletResponse response : sendAtOnce(requests)) {
				results.add((response.getStatus() == 201) ? "201" : errorCodeOf(response));
			}
		}

		assertThat(results).containsOnly("201", "ALREADY_APPLIED");
		assertThat(results).filteredOn("201"::equals).hasSize(rounds);
	}

	/** 취소는 모임을 잠그지 않아 승인 도중에 끼어들 수 있다. 승인이 먼저 차지한 자리도 되돌려야 한다 */
	@Test
	void 승인하는_사이_신청자가_취소하면_409이고_자리를_차지하지_않는다() {
		Member host = fixtures.member();
		Meeting meeting = fixtures.meeting(host);
		Participation pending = fixtures.requested(meeting, fixtures.member());

		CompletableFuture<MockHttpServletResponse> approval = new TransactionTemplate(this.transactionManager)
			.execute((status) -> {
				this.jdbcTemplate.update("update participation set status = 'CANCELED', canceled_at = ? where id = ?",
						clock.now(), pending.getId());
				CompletableFuture<MockHttpServletResponse> sent = sendAsync(approveRequest(meeting, host, pending));
				settle();

				return sent;
			});

		assertThat(errorCodeOf(approval.orTimeout(30, TimeUnit.SECONDS).join())).isEqualTo("PARTICIPATION_NOT_PENDING");
		assertThat(fixtures.find(Meeting.class, meeting.getId()).getApprovedCount()).isEqualTo(1);
	}

	/**
	 * 참가 표에 행을 넣지 못하게 막아 두 신청을 저장 직전에 함께 세웠다가 놓아준다. 한쪽이라도 저장하기 전에 참가 인덱스의 빈 구간을 잠그면 서로
	 * 기다린다
	 */
	@Test
	void 서로_다른_모임에_서로_다른_회원이_동시에_신청하면_둘_다_된다() {
		Meeting first = fixtures.meeting(fixtures.member());
		Meeting second = fixtures.meeting(fixtures.member());
		Member firstMember = fixtures.member();
		Member secondMember = fixtures.member();

		List<CompletableFuture<MockHttpServletResponse>> applications = new TransactionTemplate(this.transactionManager)
			.execute((status) -> {
				this.jdbcTemplate.queryForList("select id from participation force index (primary) for share");
				List<CompletableFuture<MockHttpServletResponse>> sent = List
					.of(sendAsync(applyRequest(first, firstMember)), sendAsync(applyRequest(second, secondMember)));
				LockWaits.awaitCount("insert into participation", 2);

				return sent;
			});

		assertThat(applications).extracting((application) -> application.orTimeout(30, TimeUnit.SECONDS).join())
			.extracting(MockHttpServletResponse::getStatus)
			.containsExactly(201, 201);
	}

	/** 정원 2명에 방장만 있는 모임 */
	private Meeting oneSeatLeft(Member host, JoinType joinType) {
		return fixtures.meeting(host, (builder) -> builder.joinType(joinType).capacity(2));
	}

	private static void assertOnlyOneSucceeded(List<MockHttpServletResponse> responses, int success, String failure) {
		assertThat(responses).filteredOn((response) -> response.getStatus() == success).hasSize(1);
		assertThat(responses).filteredOn((response) -> response.getStatus() != success)
			.extracting(ParticipationConcurrencyTest::errorCodeOf)
			.hasSize(responses.size() - 1)
			.containsOnly(failure);
	}

	/** 정원 2명이 찼고, 승인 인원이 실제 승인된 참가 행 수와 같다 */
	private void assertSeatsMatchParticipations(Meeting meeting) {
		Meeting result = fixtures.find(Meeting.class, meeting.getId());

		assertThat(result.getApprovedCount()).isEqualTo(2).isEqualTo(approvedRows(meeting));
		assertThat(result.getStatus()).isEqualTo(MeetingStatus.FULL);
	}

	private Integer approvedRows(Meeting meeting) {
		return this.jdbcTemplate.queryForObject(
				"select count(*) from participation where meeting_id = ? and status = 'APPROVED'", Integer.class,
				meeting.getId());
	}

	private MockHttpServletRequestBuilder cancelRequest(Meeting meeting, Member member) {
		return post("/api/meetings/{meetingId}/participations/me/cancel", meeting.getId()).with(auth.as(member));
	}

	private MockHttpServletRequestBuilder cancelMeetingRequest(Meeting meeting, Member host) {
		return post("/api/meetings/{meetingId}/cancel", meeting.getId()).with(auth.as(host));
	}

	private MockHttpServletRequestBuilder applyRequest(Meeting meeting, Member member) {
		return post("/api/meetings/{meetingId}/participations", meeting.getId()).with(auth.as(member));
	}

	private MockHttpServletRequestBuilder approveRequest(Meeting meeting, Member host, Participation participation) {
		return post("/api/meetings/{meetingId}/participations/{participationId}/approve", meeting.getId(),
				participation.getId())
			.with(auth.as(host));
	}

	private CompletableFuture<MockHttpServletResponse> sendAsync(MockHttpServletRequestBuilder request) {
		return CompletableFuture.supplyAsync(() -> {
			try {
				return this.mockMvc.perform(request).andReturn().getResponse();
			}
			catch (Exception ex) {
				throw new IllegalStateException(ex);
			}
		});
	}

	/** 승인 요청이 신청 행의 잠금 앞에서 멈출 때까지 기다린다 */
	private static void settle() {
		try {
			Thread.sleep(1000);
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
		}
	}

	private static String errorCodeOf(MockHttpServletResponse response) {
		try {
			return JsonPath.read(response.getContentAsString(), "$.error.code");
		}
		catch (Exception ex) {
			throw new IllegalStateException(ex);
		}
	}

	/** 요청마다 스레드 하나가 같은 순간에 보낸다 */
	private List<MockHttpServletResponse> sendAtOnce(List<MockHttpServletRequestBuilder> requests) throws Exception {
		CountDownLatch ready = new CountDownLatch(requests.size());
		CountDownLatch start = new CountDownLatch(1);
		ExecutorService executor = Executors.newFixedThreadPool(requests.size());
		try {
			List<Future<MockHttpServletResponse>> futures = new ArrayList<>();
			for (MockHttpServletRequestBuilder request : requests) {
				futures.add(executor.submit(() -> {
					ready.countDown();
					start.await();
					return this.mockMvc.perform(request).andReturn().getResponse();
				}));
			}

			ready.await(10, TimeUnit.SECONDS);
			start.countDown();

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

}
