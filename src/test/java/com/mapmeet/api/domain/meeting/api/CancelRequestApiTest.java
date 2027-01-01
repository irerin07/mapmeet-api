package com.mapmeet.api.domain.meeting.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import com.mapmeet.api.domain.meeting.domain.CancelRequest;
import com.mapmeet.api.domain.meeting.domain.CancelRequestStatus;
import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.MeetingStatus;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.support.IntegrationTestSupport;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

/** 승인된 참가자가 있는 모임의 취소 요청 API. 방장이 사유를 적어 참가자의 동의를 구한다 */
class CancelRequestApiTest extends IntegrationTestSupport {

	@Autowired
	EntityManager em;

	/** 승인 대기 신청은 요청을 막지 않고 대상 인원에도 세지 않는다 (2027-01-01 결정) */
	@Test
	void 방장이_사유를_적어_취소를_요청하면_진행_중으로_남고_모임은_그대로다() throws Exception {
		Member host = fixtures.member();
		Meeting meeting = fixtures.meeting(host);
		fixtures.approved(meeting, fixtures.member());
		fixtures.approved(meeting, fixtures.member());
		fixtures.requested(meeting, fixtures.member());

		request(host, meeting, "갑자기 일이 생겼어요").andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.cancelRequestId").isNumber());

		CancelRequest request = onlyRequest();
		assertThat(request.getStatus()).isEqualTo(CancelRequestStatus.PENDING);
		assertThat(request.getReason()).isEqualTo("갑자기 일이 생겼어요");
		assertThat(request.getEligibleCount()).isEqualTo(2);
		assertThat(request.getExpiresAt()).isEqualTo(clock.now().plusHours(2));
		assertThat(fixtures.find(Meeting.class, meeting.getId()).getStatus()).isEqualTo(MeetingStatus.RECRUITING);
	}

	@Test
	void 사유가_비어_있거나_500자를_넘으면_400() throws Exception {
		Member host = fixtures.member();
		Meeting meeting = withParticipant(host);

		request(host, meeting, " ").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"));
		request(host, meeting, "가".repeat(501)).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"));
		assertThat(requests()).isEmpty();
	}

	@Test
	void 로그인하지_않으면_401() throws Exception {
		Meeting meeting = withParticipant(fixtures.member());

		this.mockMvc
			.perform(post("/api/meetings/{meetingId}/cancel-requests", meeting.getId())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"reason\": \"개인 사정\"}"))
			.andExpect(status().isUnauthorized());
	}

	@Test
	void 없는_모임이면_404_MEETING_NOT_FOUND() throws Exception {
		this.mockMvc
			.perform(post("/api/meetings/{meetingId}/cancel-requests", Long.MAX_VALUE).with(auth.as(fixtures.member()))
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"reason\": \"개인 사정\"}"))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("MEETING_NOT_FOUND"));
	}

	@Test
	void 방장이_아니면_403_NOT_MEETING_HOST() throws Exception {
		Meeting meeting = fixtures.meeting(fixtures.member());
		Member participant = fixtures.member();
		fixtures.approved(meeting, participant);

		request(participant, meeting, "개인 사정").andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("NOT_MEETING_HOST"));
		assertThat(requests()).isEmpty();
	}

	@Test
	void 이미_종료된_모임이면_409_MEETING_NOT_ACTIVE() throws Exception {
		Member host = fixtures.member();
		Meeting meeting = withParticipant(host);
		clock.set(meeting.getCheckinEndAt());
		this.mockMvc.perform(post("/api/meetings/{meetingId}/end", meeting.getId()).with(auth.as(host)))
			.andExpect(status().isNoContent());

		request(host, meeting, "개인 사정").andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("MEETING_NOT_ACTIVE"));
	}

	@Test
	void 승인된_참가자가_없으면_409_CANCEL_REQUEST_NOT_NEEDED() throws Exception {
		Member host = fixtures.member();

		request(host, fixtures.meeting(host), "개인 사정").andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("CANCEL_REQUEST_NOT_NEEDED"));
		assertThat(requests()).isEmpty();
	}

	@Test
	void 집합_시각이_되면_409_CANCEL_REQUEST_TOO_LATE() throws Exception {
		Member host = fixtures.member();
		Meeting meeting = withParticipant(host);

		clock.set(meeting.getMeetAt());
		request(host, meeting, "개인 사정").andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("CANCEL_REQUEST_TOO_LATE"));
		assertThat(requests()).isEmpty();

		clock.set(meeting.getMeetAt().minusSeconds(1));
		request(host, meeting, "개인 사정").andExpect(status().isCreated());
	}

	@Test
	void 진행_중인_요청이_있으면_409_CANCEL_REQUEST_IN_PROGRESS이고_하나만_남는다() throws Exception {
		Member host = fixtures.member();
		Meeting meeting = withParticipant(host);
		request(host, meeting, "개인 사정").andExpect(status().isCreated());

		request(host, meeting, "다시 보냄").andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("CANCEL_REQUEST_IN_PROGRESS"));
		assertThat(onlyRequest().getReason()).isEqualTo("개인 사정");
	}

	private Meeting withParticipant(Member host) {
		Meeting meeting = fixtures.meeting(host);
		fixtures.approved(meeting, fixtures.member());

		return meeting;
	}

	private CancelRequest onlyRequest() {
		assertThat(requests()).hasSize(1);

		return requests().getFirst();
	}

	private List<CancelRequest> requests() {
		return this.em.createQuery("select r from CancelRequest r", CancelRequest.class).getResultList();
	}

	private ResultActions request(Member member, Meeting meeting, String reason) throws Exception {
		return this.mockMvc
			.perform(post("/api/meetings/{meetingId}/cancel-requests", meeting.getId()).with(auth.as(member))
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"reason\": \"" + reason + "\"}"));
	}

}
