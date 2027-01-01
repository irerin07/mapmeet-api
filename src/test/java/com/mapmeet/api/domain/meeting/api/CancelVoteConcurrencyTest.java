package com.mapmeet.api.domain.meeting.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import com.jayway.jsonpath.JsonPath;
import com.mapmeet.api.domain.meeting.domain.CancelRequest;
import com.mapmeet.api.domain.meeting.domain.CancelRequestStatus;
import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.MeetingStatus;
import com.mapmeet.api.domain.meeting.domain.Participation;
import com.mapmeet.api.domain.meeting.domain.ParticipationStatus;
import com.mapmeet.api.domain.meeting.repository.CancelRequestRepository;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.support.IntegrationTestSupport;
import org.junit.jupiter.api.RepeatedTest;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** 결과를 정하는 표가 다른 요청과 같은 순간에 들어올 때 */
class CancelVoteConcurrencyTest extends IntegrationTestSupport {

	@Autowired
	CancelRequestRepository cancelRequestRepository;

	@Autowired
	JdbcTemplate jdbcTemplate;

	/** 서로의 표를 못 세면 둘 다 과반이 아니라고 보아 결과가 나지 않는다. 두 번 처리되면 제재 기록이 둘이 된다 */
	@RepeatedTest(5)
	void 과반을_채우는_두_표가_동시에_들어와도_취소와_개설_제한은_한_번만_처리된다() throws Exception {
		Member host = fixtures.member();
		alreadyCanceledByAgreement(host);
		alreadyCanceledByAgreement(host);
		Meeting meeting = fixtures.meeting(host);
		List<Member> participants = participants(meeting, 3);
		CancelRequest request = open(meeting);

		List<MockHttpServletResponse> responses = sendAtOnce(
				participants.stream().map((member) -> voteRequest(member, request)).toList());

		assertThat(responses).filteredOn((response) -> response.getStatus() == 204).hasSize(2);
		assertThat(responses).filteredOn((response) -> response.getStatus() != 204)
			.extracting(CancelVoteConcurrencyTest::errorCodeOf)
			.containsExactly("CANCEL_REQUEST_CLOSED");
		assertThat(fixtures.find(CancelRequest.class, request.getId()).getStatus())
			.isEqualTo(CancelRequestStatus.APPROVED);
		assertThat(fixtures.find(Meeting.class, meeting.getId()).getStatus()).isEqualTo(MeetingStatus.CANCELED);
		assertThat(this.jdbcTemplate.queryForObject("select count(*) from sanction", Integer.class)).isEqualTo(1);
	}

	@RepeatedTest(5)
	void 방장이_취소_요청을_연타해도_하나만_저장된다() throws Exception {
		Member host = fixtures.member();
		Meeting meeting = fixtures.meeting(host);
		participants(meeting, 1);

		List<MockHttpServletResponse> responses = sendAtOnce(
				List.of(cancelRequest(host, meeting), cancelRequest(host, meeting)));

		assertThat(responses).extracting(MockHttpServletResponse::getStatus).containsExactlyInAnyOrder(201, 409);
		assertThat(responses).filteredOn((response) -> response.getStatus() == 409)
			.extracting(CancelVoteConcurrencyTest::errorCodeOf)
			.containsExactly("CANCEL_REQUEST_IN_PROGRESS");
	}

	/** 신청자의 취소는 모임을 잠그지 않는다. 어느 쪽이 먼저여도 둘 다 되고 신청은 승인 대기로 남지 않는다 */
	@RepeatedTest(5)
	void 모임이_취소되는_순간_대기_신청자가_신청을_취소해도_둘_다_처리된다() throws Exception {
		Meeting meeting = fixtures.meeting(fixtures.member());
		Member participant = participants(meeting, 1).getFirst();
		Member applicant = fixtures.member();
		Participation waiting = fixtures.requested(meeting, applicant);
		CancelRequest request = open(meeting);

		List<MockHttpServletResponse> responses = sendAtOnce(List.of(voteRequest(participant, request),
				post("/api/meetings/{meetingId}/participations/me/cancel", meeting.getId()).with(auth.as(applicant))));

		assertThat(responses.get(0).getStatus()).isEqualTo(204);
		if (responses.get(1).getStatus() != 204) {
			assertThat(errorCodeOf(responses.get(1))).isIn("PARTICIPATION_NOT_FOUND", "MEETING_NOT_ACTIVE");
		}

		assertThat(fixtures.find(Participation.class, waiting.getId()).getStatus()).isIn(ParticipationStatus.CANCELED,
				ParticipationStatus.REJECTED);
	}

	private void alreadyCanceledByAgreement(Member host) {
		this.jdbcTemplate.update(
				"update meeting set status = 'CANCELED', cancel_type = 'AGREED', canceled_at = ? where id = ?",
				clock.now(), fixtures.meeting(host).getId());
	}

	private List<Member> participants(Meeting meeting, int count) {
		List<Member> members = new ArrayList<>();
		for (int i = 0; i < count; i++) {
			Member member = fixtures.member();
			fixtures.approved(meeting, member);
			members.add(member);
		}

		return members;
	}

	private CancelRequest open(Meeting meeting) {
		return this.cancelRequestRepository
			.save(CancelRequest.open(fixtures.find(Meeting.class, meeting.getId()), "개인 사정", clock.now()));
	}

	private MockHttpServletRequestBuilder cancelRequest(Member host, Meeting meeting) {
		return post("/api/meetings/{meetingId}/cancel-requests", meeting.getId()).with(auth.as(host))
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"reason\": \"개인 사정\"}");
	}

	private MockHttpServletRequestBuilder voteRequest(Member member, CancelRequest request) {
		return post("/api/meetings/{meetingId}/cancel-requests/{cancelRequestId}/votes", request.getMeeting().getId(),
				request.getId())
			.with(auth.as(member))
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"agree\": true}");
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
