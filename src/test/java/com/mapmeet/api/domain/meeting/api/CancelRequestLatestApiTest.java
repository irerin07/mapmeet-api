package com.mapmeet.api.domain.meeting.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.mapmeet.api.domain.meeting.domain.CancelRequest;
import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.repository.CancelRequestRepository;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.support.IntegrationTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

/** 모임의 마지막 취소 요청 조회 API. 방장과 승인된 참가자가 사유와 결과를 본다 */
class CancelRequestLatestApiTest extends IntegrationTestSupport {

	@Autowired
	CancelRequestRepository cancelRequestRepository;

	private Member host;

	private Meeting meeting;

	private Member participant;

	private Member other;

	@BeforeEach
	void openMeeting() {
		this.host = fixtures.member();
		this.meeting = fixtures.meeting(this.host);
		this.participant = fixtures.member();
		fixtures.approved(this.meeting, this.participant);
		this.other = fixtures.member();
		fixtures.approved(this.meeting, this.other);
	}

	/** 표 수를 주면 참가자가 적은 모임에서 누가 반대했는지 드러난다 */
	@Test
	void 참가자는_사유와_끝나는_시각과_내_표를_보고_표_수는_보지_못한다() throws Exception {
		CancelRequest request = open("갑자기 일이 생겼어요");

		latest(this.participant).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.cancelRequestId").value(request.getId()))
			.andExpect(jsonPath("$.data.reason").value("갑자기 일이 생겼어요"))
			.andExpect(jsonPath("$.data.status").value("PENDING"))
			.andExpect(jsonPath("$.data.expiresAt").value("2027-01-04T12:00:00"))
			.andExpect(jsonPath("$.data.silenceCountsAsAgreement").value(true))
			.andExpect(jsonPath("$.data.myVote").value(nullValue()));

		vote(this.participant, request, false);

		String body = latest(this.participant).andExpect(jsonPath("$.data.myVote").value(false))
			.andReturn()
			.getResponse()
			.getContentAsString();
		assertThat(body).contains("\"myVote\"").doesNotContainIgnoringCase("count\"", "agreed", "disagreed");
		latest(this.host).andExpect(status().isOk()).andExpect(jsonPath("$.data.myVote").value(nullValue()));
	}

	@Test
	void 거절된_뒤_다시_요청했으면_마지막_요청을_보여_준다() throws Exception {
		CancelRequest rejected = open("첫 번째");
		vote(this.participant, rejected, false);
		vote(this.other, rejected, false);
		clock.set(this.meeting.getMeetAt().minusHours(1));
		latest(this.participant).andExpect(jsonPath("$.data.status").value("REJECTED"));

		CancelRequest again = open("두 번째");

		latest(this.participant).andExpect(jsonPath("$.data.cancelRequestId").value(again.getId()))
			.andExpect(jsonPath("$.data.reason").value("두 번째"))
			.andExpect(jsonPath("$.data.silenceCountsAsAgreement").value(false))
			.andExpect(jsonPath("$.data.myVote").value(nullValue()));
	}

	@Test
	void 승인_대기_신청자와_모르는_회원은_볼_수_없어_403_NOT_MEETING_PARTICIPANT() throws Exception {
		Member waiting = fixtures.member();
		fixtures.requested(this.meeting, waiting);
		open("개인 사정");

		latest(waiting).andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("NOT_MEETING_PARTICIPANT"));
		latest(fixtures.member()).andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("NOT_MEETING_PARTICIPANT"));
	}

	@Test
	void 취소를_요청한_적이_없으면_404_CANCEL_REQUEST_NOT_FOUND() throws Exception {
		latest(this.participant).andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("CANCEL_REQUEST_NOT_FOUND"));
	}

	@Test
	void 모임이_취소된_뒤에도_방장과_참가자가_볼_수_있다() throws Exception {
		CancelRequest request = open("개인 사정");
		vote(this.participant, request, true);
		vote(this.other, request, true);

		latest(this.participant).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.status").value("APPROVED"))
			.andExpect(jsonPath("$.data.myVote").value(true));
		latest(this.host).andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("APPROVED"));
	}

	@Test
	void 없는_모임이면_404_MEETING_NOT_FOUND() throws Exception {
		this.mockMvc
			.perform(get("/api/meetings/{meetingId}/cancel-requests/latest", Long.MAX_VALUE)
				.with(auth.as(this.participant)))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("MEETING_NOT_FOUND"));
	}

	@Test
	void 로그인하지_않으면_401() throws Exception {
		this.mockMvc.perform(get("/api/meetings/{meetingId}/cancel-requests/latest", this.meeting.getId()))
			.andExpect(status().isUnauthorized());
	}

	private CancelRequest open(String reason) {
		return this.cancelRequestRepository
			.save(CancelRequest.open(fixtures.find(Meeting.class, this.meeting.getId()), reason, clock.now()));
	}

	private ResultActions latest(Member member) throws Exception {
		return this.mockMvc.perform(
				get("/api/meetings/{meetingId}/cancel-requests/latest", this.meeting.getId()).with(auth.as(member)));
	}

	private void vote(Member member, CancelRequest request, boolean agree) throws Exception {
		this.mockMvc
			.perform(post("/api/meetings/{meetingId}/cancel-requests/{cancelRequestId}/votes", this.meeting.getId(),
					request.getId())
				.with(auth.as(member))
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"agree\": " + agree + "}"))
			.andExpect(status().isNoContent());
	}

}
