package com.mapmeet.api.domain.member.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.support.IntegrationTestSupport;
import com.mapmeet.api.support.TestFixtures;
import org.junit.jupiter.api.Test;

import org.springframework.http.MediaType;

/** 액세스 토큰은 만료(30분)까지 남지만, 탈퇴하거나 영구 정지된 회원은 이미 로그인한 기기에서도 바로 이용할 수 없다 */
class LeftoverAccessTokenTest extends IntegrationTestSupport {

	/** 회원을 따로 확인하지 않는 조회 API에서도 막혀야 한다 */
	@Test
	void 탈퇴한_회원의_남은_토큰은_401_UNAUTHORIZED() throws Exception {
		Member member = this.fixtures.member();
		withdraw(member);

		this.mockMvc.perform(get("/api/me/meetings").with(this.auth.as(member)))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
	}

	@Test
	void 탈퇴한_회원의_남은_토큰을_붙여도_로그인이_필요_없는_API는_된다() throws Exception {
		Member member = this.fixtures.member();
		withdraw(member);

		this.mockMvc.perform(get("/api/categories").with(this.auth.as(member))).andExpect(status().isOk());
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
