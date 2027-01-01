package com.mapmeet.api.domain.meeting.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;

import com.mapmeet.api.domain.meeting.domain.CancelRequest;
import com.mapmeet.api.domain.meeting.domain.CancelRequestStatus;
import com.mapmeet.api.domain.meeting.domain.CancelType;
import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.MeetingStatus;
import com.mapmeet.api.domain.meeting.domain.Participation;
import com.mapmeet.api.domain.meeting.domain.ParticipationStatus;
import com.mapmeet.api.domain.meeting.repository.CancelRequestRepository;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.support.IntegrationTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;

/** 취소 요청에 대한 참가자의 투표 API. 참가자는 3명이라 2명이 같은 쪽이면 결과가 정해진다 */
class CancelVoteApiTest extends IntegrationTestSupport {

	@Autowired
	CancelRequestRepository cancelRequestRepository;

	@Autowired
	JdbcTemplate jdbcTemplate;

	private Member host;

	private Meeting meeting;

	private Member first;

	private Member second;

	private Member third;

	@BeforeEach
	void openMeeting() {
		this.host = fixtures.member();
		this.meeting = fixtures.meeting(this.host, (builder) -> builder.capacity(10));
		this.first = participant();
		this.second = participant();
		this.third = participant();
	}

	@Test
	void 없는_모임이면_404_MEETING_NOT_FOUND() throws Exception {
		this.mockMvc
			.perform(post("/api/meetings/{meetingId}/cancel-requests/{cancelRequestId}/votes", Long.MAX_VALUE, 1)
				.with(auth.as(this.first))
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"agree\": true}"))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("MEETING_NOT_FOUND"));
	}

	@Test
	void 과반이_동의하면_나머지_표를_기다리지_않고_모임이_취소된다() throws Exception {
		CancelRequest request = open();

		vote(this.first, request, true).andExpect(status().isNoContent());
		assertThat(statusOf(request)).isEqualTo(CancelRequestStatus.PENDING);
		assertThat(reloadedMeeting().getStatus()).isEqualTo(MeetingStatus.RECRUITING);

		clock.set(clock.now().plusMinutes(5));
		vote(this.second, request, true).andExpect(status().isNoContent());

		CancelRequest approved = fixtures.find(CancelRequest.class, request.getId());
		assertThat(approved.getStatus()).isEqualTo(CancelRequestStatus.APPROVED);
		assertThat(approved.getResolvedAt()).isEqualTo(clock.now());
		Meeting canceled = reloadedMeeting();
		assertThat(canceled.getStatus()).isEqualTo(MeetingStatus.CANCELED);
		assertThat(canceled.getCancelType()).isEqualTo(CancelType.AGREED);
		assertThat(canceled.getCanceledAt()).isEqualTo(clock.now());
		assertThat(canceled.getApprovedCount()).isEqualTo(4);
		assertThat(this.jdbcTemplate.queryForObject("select updated_at from meeting where id = ?", LocalDateTime.class,
				this.meeting.getId()))
			.isEqualTo(clock.now());
	}

	@Test
	void 과반이_반대하면_바로_거절되고_모임은_그대로다() throws Exception {
		CancelRequest request = open();

		vote(this.first, request, false).andExpect(status().isNoContent());
		vote(this.second, request, false).andExpect(status().isNoContent());

		assertThat(statusOf(request)).isEqualTo(CancelRequestStatus.REJECTED);
		assertThat(reloadedMeeting().getStatus()).isEqualTo(MeetingStatus.RECRUITING);
	}

	/** 방장이 거절한 것이 아니므로 재신청을 막는 거절과 구분해 남긴다 */
	@Test
	void 동의로_취소되면_이_모임의_승인_대기_신청만_자동_거절된다() throws Exception {
		Participation waiting = fixtures.requested(this.meeting, fixtures.member());
		Participation waitingElsewhere = fixtures.requested(fixtures.meeting(fixtures.member()), fixtures.member());
		CancelRequest request = open();

		vote(this.first, request, true);
		vote(this.second, request, true).andExpect(status().isNoContent());

		Participation rejected = fixtures.find(Participation.class, waiting.getId());
		assertThat(rejected.getStatus()).isEqualTo(ParticipationStatus.REJECTED);
		assertThat(rejected.isAutoRejected()).isTrue();
		assertThat(rejected.getDecidedAt()).isEqualTo(clock.now());
		assertThat(fixtures.find(Participation.class, waitingElsewhere.getId()).getStatus())
			.isEqualTo(ParticipationStatus.REQUESTED);
	}

	@Test
	void 방장과_승인_대기_신청자와_모르는_회원은_투표할_수_없어_403_NOT_MEETING_PARTICIPANT() throws Exception {
		Member waiting = fixtures.member();
		fixtures.requested(this.meeting, waiting);
		CancelRequest request = open();

		for (Member member : new Member[] { this.host, waiting, fixtures.member() }) {
			vote(member, request, true).andExpect(status().isForbidden())
				.andExpect(jsonPath("$.error.code").value("NOT_MEETING_PARTICIPANT"));
		}

		assertThat(votes()).isZero();
	}

	@Test
	void 두_번_투표하면_409_ALREADY_VOTED이고_처음_표가_남는다() throws Exception {
		CancelRequest request = open();
		vote(this.first, request, false).andExpect(status().isNoContent());

		vote(this.first, request, true).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("ALREADY_VOTED"));

		assertThat(votes()).isEqualTo(1);
		assertThat(this.jdbcTemplate.queryForObject("select agree from cancel_vote", Boolean.class)).isFalse();
	}

	@Test
	void 이미_결과가_나온_요청이면_409_CANCEL_REQUEST_CLOSED() throws Exception {
		CancelRequest request = open();
		vote(this.first, request, false);
		vote(this.second, request, false);

		vote(this.third, request, true).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("CANCEL_REQUEST_CLOSED"));
		assertThat(votes()).isEqualTo(2);
	}

	/** 끝내는 작업이 아직 돌지 않았어도 늦게 온 표로 결과가 바뀌면 안 된다 */
	@Test
	void 시간이_다_된_요청이면_작업이_돌기_전이어도_409_CANCEL_REQUEST_CLOSED() throws Exception {
		CancelRequest request = open();
		clock.set(request.getExpiresAt());

		vote(this.first, request, false).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("CANCEL_REQUEST_CLOSED"));
		assertThat(votes()).isZero();

		clock.set(request.getExpiresAt().minusSeconds(1));
		vote(this.first, request, false).andExpect(status().isNoContent());
	}

	@Test
	void 없는_요청이거나_다른_모임의_요청이면_404_CANCEL_REQUEST_NOT_FOUND() throws Exception {
		Meeting other = fixtures.meeting(fixtures.member());
		fixtures.approved(other, fixtures.member());
		CancelRequest requestOfOther = this.cancelRequestRepository
			.save(CancelRequest.open(other, "개인 사정", clock.now()));

		vote(this.first, requestOfOther, true).andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("CANCEL_REQUEST_NOT_FOUND"));
		assertThat(votes()).isZero();
	}

	@Test
	void 동의_여부를_보내지_않으면_400() throws Exception {
		CancelRequest request = open();

		this.mockMvc
			.perform(post("/api/meetings/{meetingId}/cancel-requests/{cancelRequestId}/votes", this.meeting.getId(),
					request.getId())
				.with(auth.as(this.first))
				.contentType(MediaType.APPLICATION_JSON)
				.content("{}"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"));
	}

	@Test
	void 로그인하지_않으면_401() throws Exception {
		CancelRequest request = open();

		this.mockMvc
			.perform(post("/api/meetings/{meetingId}/cancel-requests/{cancelRequestId}/votes", this.meeting.getId(),
					request.getId())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"agree\": true}"))
			.andExpect(status().isUnauthorized());
	}

	private Member participant() {
		Member member = fixtures.member();
		fixtures.approved(this.meeting, member);

		return member;
	}

	private CancelRequest open() {
		return this.cancelRequestRepository.save(CancelRequest.open(reloadedMeeting(), "개인 사정", clock.now()));
	}

	private Meeting reloadedMeeting() {
		return fixtures.find(Meeting.class, this.meeting.getId());
	}

	private CancelRequestStatus statusOf(CancelRequest request) {
		return fixtures.find(CancelRequest.class, request.getId()).getStatus();
	}

	private Integer votes() {
		return this.jdbcTemplate.queryForObject("select count(*) from cancel_vote", Integer.class);
	}

	private ResultActions vote(Member member, CancelRequest request, boolean agree) throws Exception {
		return this.mockMvc.perform(post("/api/meetings/{meetingId}/cancel-requests/{cancelRequestId}/votes",
				this.meeting.getId(), request.getId())
			.with(auth.as(member))
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"agree\": " + agree + "}"));
	}

}
