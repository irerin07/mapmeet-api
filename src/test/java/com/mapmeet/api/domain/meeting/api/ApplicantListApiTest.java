package com.mapmeet.api.domain.meeting.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;

import java.util.Map;

import com.jayway.jsonpath.JsonPath;
import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.Participation;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.support.IntegrationTestSupport;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;

/** 방장의 신청자 목록 API. 어떤 신청이 나오는지와 순서는 ApplicantQueryTest가 맡는다 */
class ApplicantListApiTest extends IntegrationTestSupport {

	@Autowired
	JdbcTemplate jdbcTemplate;

	@Test
	void 방장은_신청자의_프로필을_본다() throws Exception {
		Member host = fixtures.member();
		Meeting meeting = fixtures.meeting(host);
		Member applicant = fixtures.member();
		this.jdbcTemplate.update("update member set bio = ?, profile_image_url = ? where id = ?", "골뱅이를 좋아해요",
				"https://img.test/1.png", applicant.getId());
		Participation participation = fixtures.requested(meeting, applicant);

		applicants(host, meeting.getId()).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.length()").value(1))
			.andExpect(jsonPath("$.data[0].participationId").value(participation.getId()))
			.andExpect(jsonPath("$.data[0].memberId").value(applicant.getId()))
			.andExpect(jsonPath("$.data[0].nickname").value(applicant.getNickname()))
			.andExpect(jsonPath("$.data[0].admin").value(false))
			.andExpect(jsonPath("$.data[0].profileImageUrl").value("https://img.test/1.png"))
			.andExpect(jsonPath("$.data[0].bio").value("골뱅이를 좋아해요"))
			.andExpect(jsonPath("$.data[0].requestedAt").isNotEmpty())
			.andExpect(jsonPath("$.page.hasNext").value(false));
	}

	@Test
	void 실명과_이메일은_주지_않는다() throws Exception {
		Member host = fixtures.member();
		Meeting meeting = fixtures.meeting(host);
		Member applicant = fixtures.member();
		fixtures.requested(meeting, applicant);

		applicants(host, meeting.getId()).andExpect(status().isOk())
			.andExpect(content().string(not(containsString(applicant.getRealName()))))
			.andExpect(content().string(not(containsString(applicant.getEmail()))));
	}

	/** 본인인증으로 얻은 정보다. 방장이 정한 성별·연령대 조건은 서버가 검사하므로 방장에게 따로 보여 주지 않는다 */
	@Test
	void 성별과_나이는_주지_않는다() throws Exception {
		Member host = fixtures.member();
		Meeting meeting = fixtures.meeting(host);
		fixtures.requested(meeting, fixtures.member());

		String body = applicants(host, meeting.getId()).andExpect(status().isOk())
			.andReturn()
			.getResponse()
			.getContentAsString();

		assertThat(JsonPath.<Map<String, Object>>read(body, "$.data[0]")).containsOnlyKeys("participationId",
				"memberId", "nickname", "admin", "profileImageUrl", "bio", "requestedAt");
	}

	@Test
	void 운영자_신청자는_운영자로_표시한다() throws Exception {
		Member host = fixtures.member();
		Meeting meeting = fixtures.meeting(host);
		fixtures.requested(meeting, fixtures.admin());

		applicants(host, meeting.getId()).andExpect(jsonPath("$.data[0].admin").value(true));
	}

	@Test
	void 로그인하지_않으면_401() throws Exception {
		Meeting meeting = fixtures.meeting(fixtures.member());

		this.mockMvc.perform(get("/api/meetings/{meetingId}/applicants", meeting.getId()))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
	}

	@Test
	void 방장이_아니면_신청자_본인이어도_403_NOT_MEETING_HOST() throws Exception {
		Meeting meeting = fixtures.meeting(fixtures.member());
		Member applicant = fixtures.member();
		fixtures.requested(meeting, applicant);

		applicants(applicant, meeting.getId()).andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("NOT_MEETING_HOST"));
	}

	@Test
	void 없는_모임이면_404_MEETING_NOT_FOUND() throws Exception {
		Member host = fixtures.member();
		Meeting meeting = fixtures.meeting(host);

		applicants(host, meeting.getId() + 1000).andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("MEETING_NOT_FOUND"));
	}

	private ResultActions applicants(Member member, long meetingId) throws Exception {
		return this.mockMvc.perform(get("/api/meetings/{meetingId}/applicants", meetingId).with(auth.as(member)));
	}

}
