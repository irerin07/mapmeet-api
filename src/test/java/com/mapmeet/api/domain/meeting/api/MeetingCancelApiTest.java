package com.mapmeet.api.domain.meeting.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;

import com.mapmeet.api.domain.meeting.domain.CancelType;
import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.MeetingStatus;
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

	private ResultActions cancel(Member member, Meeting meeting) throws Exception {
		return this.mockMvc.perform(post("/api/meetings/{meetingId}/cancel", meeting.getId()).with(auth.as(member)));
	}

}
