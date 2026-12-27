package com.mapmeet.api.domain.meeting.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;

import com.mapmeet.api.domain.meeting.domain.CancelType;
import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.MeetingStatus;
import com.mapmeet.api.domain.meeting.domain.Participation;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.support.IntegrationTestSupport;
import org.junit.jupiter.api.Test;

import org.springframework.test.web.servlet.ResultActions;

/** 방장의 모임 취소 API. 승인된 참가자가 없는 모임만 바로 취소한다 */
class MeetingCancelApiTest extends IntegrationTestSupport {

	@Test
	void 참가자_없는_모임은_집합_시각이_지났어도_방장이_취소할_수_있다() throws Exception {
		Member host = fixtures.member();
		Meeting meeting = fixtures.meeting(host);
		LocalDateTime now = meeting.getMeetAt().plusHours(1);
		clock.set(now);

		cancel(host, meeting).andExpect(status().isNoContent());

		Meeting canceled = fixtures.find(Meeting.class, meeting.getId());
		assertThat(canceled.getStatus()).isEqualTo(MeetingStatus.CANCELED);
		assertThat(canceled.getCanceledAt()).isEqualTo(now);
		assertThat(canceled.getCancelType()).isEqualTo(CancelType.NO_PARTICIPANTS);
	}

	@Test
	void 로그인하지_않으면_401() throws Exception {
		Meeting meeting = fixtures.meeting(fixtures.member());

		this.mockMvc.perform(post("/api/meetings/{meetingId}/cancel", meeting.getId()))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
	}

	@Test
	void 방장이_아니면_403_NOT_MEETING_HOST() throws Exception {
		Meeting meeting = fixtures.meeting(fixtures.member());

		cancel(fixtures.member(), meeting).andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("NOT_MEETING_HOST"));
		assertThat(statusOf(meeting)).isEqualTo(MeetingStatus.RECRUITING);
	}

	@Test
	void 없는_모임이면_404_MEETING_NOT_FOUND() throws Exception {
		Member host = fixtures.member();
		Meeting meeting = fixtures.meeting(host);

		this.mockMvc.perform(post("/api/meetings/{meetingId}/cancel", meeting.getId() + 1000).with(auth.as(host)))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("MEETING_NOT_FOUND"));
	}

	@Test
	void 이미_취소한_모임이면_409_MEETING_NOT_ACTIVE이고_취소_시각은_그대로다() throws Exception {
		Member host = fixtures.member();
		Meeting meeting = fixtures.meeting(host);
		LocalDateTime canceledAt = clock.now();
		cancel(host, meeting).andExpect(status().isNoContent());
		clock.set(canceledAt.plusHours(1));

		cancel(host, meeting).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("MEETING_NOT_ACTIVE"));
		assertThat(fixtures.find(Meeting.class, meeting.getId()).getCanceledAt()).isEqualTo(canceledAt);
	}

	/** 2026-12-27 결정: 화면에 이미 '완료'로 나오므로 자동 종료 작업이 돌기 전이어도 막는다 */
	@Test
	void 집합_48시간이_지나_완료로_보이는_모임이면_409_MEETING_NOT_ACTIVE() throws Exception {
		Member host = fixtures.member();
		Meeting meeting = fixtures.meeting(host);
		clock.set(meeting.getMeetAt().plusHours(48));

		cancel(host, meeting).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("MEETING_NOT_ACTIVE"));
		assertThat(statusOf(meeting)).isEqualTo(MeetingStatus.RECRUITING);
	}

	/** 참가자가 있는 모임은 과반수 동의로 취소한다 (로드맵 15번) */
	@Test
	void 승인된_참가자가_있으면_409_CANCEL_REQUIRES_AGREEMENT() throws Exception {
		Member host = fixtures.member();
		Meeting meeting = fixtures.meeting(host);
		fixtures.approved(meeting, fixtures.member());

		cancel(host, meeting).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("CANCEL_REQUIRES_AGREEMENT"));
		assertThat(statusOf(meeting)).isEqualTo(MeetingStatus.RECRUITING);
	}

	/** 2026-12-27 결정: 기다리는 사람이 있으면 방장이 먼저 거절한다 */
	@Test
	void 승인_대기_신청이_있으면_409_PENDING_APPLICATIONS_EXIST이고_방장이_거절하면_취소할_수_있다() throws Exception {
		Member host = fixtures.member();
		Meeting meeting = fixtures.meeting(host);
		Participation waiting = fixtures.requested(meeting, fixtures.member());

		cancel(host, meeting).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("PENDING_APPLICATIONS_EXIST"));
		assertThat(statusOf(meeting)).isEqualTo(MeetingStatus.RECRUITING);

		this.mockMvc
			.perform(post("/api/meetings/{meetingId}/participations/{participationId}/reject", meeting.getId(),
					waiting.getId())
				.with(auth.as(host)))
			.andExpect(status().isNoContent());
		cancel(host, meeting).andExpect(status().isNoContent());
	}

	private MeetingStatus statusOf(Meeting meeting) {
		return fixtures.find(Meeting.class, meeting.getId()).getStatus();
	}

	private ResultActions cancel(Member member, Meeting meeting) throws Exception {
		return this.mockMvc.perform(post("/api/meetings/{meetingId}/cancel", meeting.getId()).with(auth.as(member)));
	}

}
