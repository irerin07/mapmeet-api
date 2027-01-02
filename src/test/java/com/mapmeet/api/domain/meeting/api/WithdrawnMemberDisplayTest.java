package com.mapmeet.api.domain.meeting.api;

import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.support.IntegrationTestSupport;
import com.mapmeet.api.support.TestFixtures;
import org.junit.jupiter.api.Test;

import org.springframework.http.MediaType;

/** 탈퇴한 회원은 모임에 남지만 닉네임이 비어, 화면이 '탈퇴한 회원'으로 보여 준다 */
class WithdrawnMemberDisplayTest extends IntegrationTestSupport {

	@Test
	void 끝난_모임의_방장이_탈퇴하면_상세에서_닉네임이_null이다() throws Exception {
		Member host = this.fixtures.member();
		Meeting meeting = this.fixtures.meeting(host);
		this.clock.set(meeting.getMeetAt().plusHours(48));
		withdraw(host);

		this.mockMvc
			.perform(get("/api/meetings/{meetingId}", meeting.getId()).with(this.auth.as(this.fixtures.member())))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.host.memberId").value(host.getId()))
			.andExpect(jsonPath("$.data.host.nickname").value(nullValue()));
	}

	/** 마감이 지난 신청은 탈퇴를 막지 않아, 자동 거절될 때까지 잠시 목록에 남을 수 있다 */
	@Test
	void 마감이_지난_신청자가_탈퇴하면_신청자_목록에서_닉네임과_프로필이_null이다() throws Exception {
		Member host = this.fixtures.member();
		Member applicant = this.fixtures.member();
		Meeting meeting = this.fixtures.meeting(host);
		this.fixtures.requested(meeting, applicant);
		this.clock.set(meeting.getCancelDeadlineAt());
		withdraw(applicant);

		this.mockMvc.perform(get("/api/meetings/{meetingId}/applicants", meeting.getId()).with(this.auth.as(host)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data[0].memberId").value(applicant.getId()))
			.andExpect(jsonPath("$.data[0].nickname").value(nullValue()))
			.andExpect(jsonPath("$.data[0].profileImageUrl").value(nullValue()))
			.andExpect(jsonPath("$.data[0].bio").value(nullValue()));
	}

	private void withdraw(Member member) throws Exception {
		this.mockMvc
			.perform(post("/api/me/withdrawal").with(this.auth.as(member))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"password": "%s"}""".formatted(TestFixtures.RAW_PASSWORD)))
			.andExpect(status().isNoContent());
	}

}
