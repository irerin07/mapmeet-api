package com.mapmeet.api.domain.member.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.support.IntegrationTestSupport;
import com.mapmeet.api.support.TestFixtures;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;

/**
 * 로그아웃. 받은 리프레시 토큰이 속한 로그인 묶음을 통째로 지운다. 액세스 토큰은 만료(30분)까지 남는다.
 */
class LogoutApiTest extends IntegrationTestSupport {

	@Autowired
	JdbcTemplate jdbcTemplate;

	@Test
	void 로그아웃하면_204이고_그_로그인_묶음의_토큰이_모두_지워져_재발급할_수_없다() throws Exception {
		Member member = this.fixtures.member();
		String first = loginRefreshToken(member);
		String latest = refreshToken(send("/api/auth/refresh", first));

		send("/api/auth/logout", latest).andExpect(status().isNoContent());

		assertThat(this.jdbcTemplate.queryForObject("select count(*) from refresh_token where member_id = ?",
				Integer.class, member.getId()))
			.isZero();
		send("/api/auth/refresh", latest).andExpect(status().isUnauthorized());
	}

	@Test
	void 이미_없는_토큰으로_로그아웃해도_같은_204() throws Exception {
		send("/api/auth/logout", "unknown-token").andExpect(status().isNoContent());
	}

	@Test
	void 리프레시_토큰이_43자를_넘으면_400() throws Exception {
		send("/api/auth/logout", "a".repeat(44)).andExpect(status().isBadRequest());
	}

	@Test
	void 한_기기에서_로그아웃해도_다른_기기의_로그인은_남는다() throws Exception {
		Member member = this.fixtures.member();
		String phone = loginRefreshToken(member);
		String tablet = loginRefreshToken(member);

		send("/api/auth/logout", phone).andExpect(status().isNoContent());

		send("/api/auth/refresh", tablet).andExpect(status().isOk());
	}

	private String loginRefreshToken(Member member) throws Exception {
		return refreshToken(
				this.mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("""
						{"email": "%s", "password": "%s"}""".formatted(member.getEmail(), TestFixtures.RAW_PASSWORD))));
	}

	private ResultActions send(String path, String refreshToken) throws Exception {
		return this.mockMvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content("""
				{"refreshToken": "%s"}""".formatted(refreshToken)));
	}

	private static String refreshToken(ResultActions result) throws Exception {
		String body = result.andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
		return JsonPath.read(body, "$.data.refreshToken");
	}

}
