package com.mapmeet.api.domain.member.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.mapmeet.api.support.IntegrationTestSupport;
import org.junit.jupiter.api.Test;

import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

/**
 * 로그인 입력 형식. 이메일은 비어 있으면 안 되고 255자(DB 컬럼 길이)까지, 비밀번호는 비어 있으면 안 되고 64자(가입 때 최대 길이)까지. 형식만
 * 맞으면 검증을 통과해 자격 증명 검사(401)까지 간다.
 */
class LoginValidationApiTest extends IntegrationTestSupport {

	private static final String DOMAIN = "@test.dev";

	@Test
	void 이메일이_비어_있으면_400() throws Exception {
		login("   ", "password1").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"));
	}

	@Test
	void 이메일이_없으면_400() throws Exception {
		perform("{\"password\": \"password1\"}").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"));
	}

	@Test
	void 비밀번호가_비어_있으면_400() throws Exception {
		login("andy@test.dev", "").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"));
	}

	@Test
	void 이메일이_256자면_400() throws Exception {
		login("a".repeat(256 - DOMAIN.length()) + DOMAIN, "password1").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"));
	}

	@Test
	void 이메일이_255자면_형식_검증을_통과한다() throws Exception {
		login("a".repeat(255 - DOMAIN.length()) + DOMAIN, "password1").andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("INVALID_CREDENTIALS"));
	}

	@Test
	void 비밀번호가_65자면_400() throws Exception {
		login("andy@test.dev", "a1".repeat(32) + "a").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"));
	}

	@Test
	void 비밀번호가_64자면_형식_검증을_통과한다() throws Exception {
		login("andy@test.dev", "a1".repeat(32)).andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("INVALID_CREDENTIALS"));
	}

	private ResultActions login(String email, String password) throws Exception {
		return perform("""
				{"email": "%s", "password": "%s"}""".formatted(email, password));
	}

	private ResultActions perform(String body) throws Exception {
		return this.mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(body));
	}

}
