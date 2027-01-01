package com.mapmeet.api.domain.meeting.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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

/** 취소 요청 중에 참가자가 나가면 남은 참가자만으로 다시 판정한다 (2027-01-01 결정) */
class CancelRequestLeaveTest extends IntegrationTestSupport {

	@Autowired
	CancelRequestRepository cancelRequestRepository;

	@Autowired
	JdbcTemplate jdbcTemplate;

	private Member host;

	private Meeting meeting;

	private Member first;

	private Member second;

	private Member third;

	private Participation participationOfThird;

	@BeforeEach
	void openMeeting() {
		this.host = fixtures.member();
		this.meeting = fixtures.meeting(this.host);
		this.first = fixtures.member();
		this.second = fixtures.member();
		this.third = fixtures.member();
		fixtures.approved(this.meeting, this.first);
		fixtures.approved(this.meeting, this.second);
		this.participationOfThird = fixtures.approved(this.meeting, this.third);
	}

	@Test
	void 나간_사람을_빼면_동의가_과반이_될_때_모임이_취소되고_비운_자리도_남는다() throws Exception {
		CancelRequest request = open();
		vote(this.first, request, true);

		leave(this.second);
		assertThat(statusOf(request)).isEqualTo(CancelRequestStatus.PENDING);

		leave(this.third);
		assertThat(statusOf(request)).isEqualTo(CancelRequestStatus.APPROVED);
		Meeting canceled = reloadedMeeting();
		assertThat(canceled.getStatus()).isEqualTo(MeetingStatus.CANCELED);
		assertThat(canceled.getCancelType()).isEqualTo(CancelType.AGREED);
		assertThat(canceled.getApprovedCount()).isEqualTo(2);
		assertThat(fixtures.find(Participation.class, this.participationOfThird.getId()).getStatus())
			.isEqualTo(ParticipationStatus.CANCELED);
	}

	@Test
	void 나간_사람을_빼면_모두_투표한_동수가_될_때_바로_거절된다() throws Exception {
		CancelRequest request = open();
		vote(this.first, request, true);
		vote(this.second, request, false);
		assertThat(statusOf(request)).isEqualTo(CancelRequestStatus.PENDING);

		leave(this.third);

		assertThat(statusOf(request)).isEqualTo(CancelRequestStatus.REJECTED);
		assertThat(reloadedMeeting().getStatus()).isEqualTo(MeetingStatus.RECRUITING);
	}

	@Test
	void 신청_마감_뒤에_나가서_모임이_취소돼도_늦은_취소가_함께_기록된다() throws Exception {
		clock.set(this.meeting.getCancelDeadlineAt());
		CancelRequest request = open();
		vote(this.first, request, true);
		leave(this.second);

		leave(this.third);

		assertThat(reloadedMeeting().getStatus()).isEqualTo(MeetingStatus.CANCELED);
		assertThat(this.jdbcTemplate.queryForList("select type from penalty_event where member_id = ?", String.class,
				this.third.getId()))
			.containsExactly("LATE_CANCEL");
	}

	@Test
	void 모두_나가면_요청을_닫고_방장이_동의_없이_취소할_수_있다() throws Exception {
		CancelRequest request = open();
		vote(this.first, request, true);

		leave(this.first);
		leave(this.second);
		leave(this.third);

		assertThat(statusOf(request)).isEqualTo(CancelRequestStatus.REJECTED);
		assertThat(reloadedMeeting().getStatus()).isEqualTo(MeetingStatus.RECRUITING);
		this.mockMvc.perform(post("/api/meetings/{meetingId}/cancel", this.meeting.getId()).with(auth.as(this.host)))
			.andExpect(status().isNoContent());
		assertThat(reloadedMeeting().getCancelType()).isEqualTo(CancelType.NO_PARTICIPANTS);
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

	private void leave(Member member) throws Exception {
		this.mockMvc
			.perform(post("/api/meetings/{meetingId}/participations/me/cancel", this.meeting.getId())
				.with(auth.as(member)))
			.andExpect(status().isNoContent());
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
