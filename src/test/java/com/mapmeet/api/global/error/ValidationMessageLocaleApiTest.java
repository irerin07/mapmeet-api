package com.mapmeet.api.global.error;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.mapmeet.api.support.IntegrationTestSupport;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** 입력값 오류 문구는 요청 언어(Accept-Language)와 상관없이 같은 한국어로 나간다 */
class ValidationMessageLocaleApiTest extends IntegrationTestSupport {

	@ParameterizedTest
	@NullSource
	@ValueSource(strings = { "ko", "en" })
	void 필수값이_비면_요청_언어와_상관없이_한국어로_알린다(String language) throws Exception {
		MockHttpServletRequestBuilder request = post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
			.content("""
					{"email": " ", "password": "password1"}
					""");
		if (language != null) {
			request.header(HttpHeaders.ACCEPT_LANGUAGE, language);
		}

		this.mockMvc.perform(request)
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.fieldErrors[0].field").value("email"))
			.andExpect(jsonPath("$.error.fieldErrors[0].message").value("필수 입력값입니다."));
	}

}
