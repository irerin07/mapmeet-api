package com.mapmeet.api.global.error;

import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.support.IntegrationTestSupport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 * 모든 오류는 {"error": {"code", "message"}} 모양이다. Spring Security와 Spring MVC가 내는 오류도 같다.
 */
class ErrorEnvelopeApiTest extends IntegrationTestSupport {

	@Test
	void 토큰이_없으면_401_UNAUTHORIZED() throws Exception {
		this.mockMvc.perform(get("/api/meetings"))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"))
			.andExpect(jsonPath("$.error.message").value("로그인이 필요합니다."));
	}

	@Test
	void 토큰이_잘못되면_401_UNAUTHORIZED() throws Exception {
		this.mockMvc.perform(get("/api/meetings").header("Authorization", "Bearer broken.token.value"))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
	}

	@Test
	void 권한이_없으면_403_ACCESS_DENIED() throws Exception {
		this.mockMvc.perform(get("/api/admin/reports").with(this.auth.as(this.fixtures.member())))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("ACCESS_DENIED"))
			.andExpect(jsonPath("$.error.message").value("권한이 없습니다."));
	}

	@Test
	void 없는_주소는_404_NOT_FOUND() throws Exception {
		this.mockMvc.perform(get("/api/no-such-thing").with(this.auth.as(this.fixtures.member())))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("NOT_FOUND"));
	}

	@Test
	void 허용되지_않은_메서드는_405_METHOD_NOT_ALLOWED() throws Exception {
		this.mockMvc.perform(get("/api/auth/signup"))
			.andExpect(status().isMethodNotAllowed())
			.andExpect(jsonPath("$.error.code").value("METHOD_NOT_ALLOWED"));
	}

	@Test
	void 지원하지_않는_본문_형식은_415_UNSUPPORTED_MEDIA_TYPE() throws Exception {
		this.mockMvc.perform(post("/api/auth/signup").contentType(MediaType.TEXT_PLAIN).content("hello"))
			.andExpect(status().isUnsupportedMediaType())
			.andExpect(jsonPath("$.error.code").value("UNSUPPORTED_MEDIA_TYPE"));
	}

	/** 응답을 만들지 못하면 이미 저장된 신청이 실패로 보인다 */
	@ParameterizedTest
	@ValueSource(strings = { "application/xml", "garbage" })
	void JSON이_아닌_응답을_원해도_성공과_오류_모두_JSON으로_답한다(String accept) throws Exception {
		Meeting meeting = this.fixtures.meeting(this.fixtures.member());
		RequestPostProcessor applicant = this.auth.as(this.fixtures.member());

		this.mockMvc
			.perform(post("/api/meetings/{meetingId}/participations", meeting.getId()).with(applicant)
				.header("Accept", accept))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.status").value("REQUESTED"));
		this.mockMvc
			.perform(post("/api/meetings/{meetingId}/participations", meeting.getId()).with(applicant)
				.header("Accept", accept))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("ALREADY_APPLIED"));
	}

	@Test
	void 예상_못_한_오류는_500_INTERNAL_ERROR이고_내부_메시지를_드러내지_않는다() throws Exception {
		this.mockMvc.perform(get("/test/error").with(this.auth.as(this.fixtures.member())))
			.andExpect(status().isInternalServerError())
			.andExpect(jsonPath("$.error.code").value("INTERNAL_ERROR"))
			.andExpect(content().string(not(containsString("내부 정보"))));
	}

	@Test
	void 성공_응답과_달리_오류에는_data가_없다() throws Exception {
		this.mockMvc.perform(get("/api/meetings")).andExpect(jsonPath("$.data").doesNotExist());
	}

}
