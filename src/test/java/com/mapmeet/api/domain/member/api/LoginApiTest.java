package com.mapmeet.api.domain.member.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

import com.jayway.jsonpath.JsonPath;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.global.security.JwtTokenProvider;
import com.mapmeet.api.support.IntegrationTestSupport;
import com.mapmeet.api.support.TestFixtures;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.test.web.servlet.ResultActions;

/**
 * 로그인 API. 기준 시각은 TestClock 기본값 2027-01-04 10:00.
 */
class LoginApiTest extends IntegrationTestSupport {

	@Autowired
	JwtTokenProvider jwtTokenProvider;

	@Autowired
	JdbcTemplate jdbcTemplate;

	@Test
	void 맞는_이메일과_비밀번호면_액세스_토큰과_리프레시_토큰을_주고_리프레시_토큰은_해시만_저장한다() throws Exception {
		Member member = this.fixtures.member();

		String body = login(member.getEmail(), TestFixtures.RAW_PASSWORD).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.accessToken").isString())
			.andExpect(jsonPath("$.data.refreshToken").isString())
			.andReturn()
			.getResponse()
			.getContentAsString();
		String accessToken = JsonPath.read(body, "$.data.accessToken");
		String refreshToken = JsonPath.read(body, "$.data.refreshToken");

		Authentication authentication = this.jwtTokenProvider.authenticate(accessToken).orElseThrow();
		assertThat(authentication.getPrincipal()).isEqualTo(member.getId());

		List<Map<String, Object>> rows = this.jdbcTemplate
			.queryForList("select * from refresh_token where member_id = ?", member.getId());
		assertThat(rows).hasSize(1);
		Map<String, Object> row = rows.get(0);
		assertThat(row.get("token_hash")).isEqualTo(sha256(refreshToken)).isNotEqualTo(refreshToken);
		assertThat(row.get("family_id")).isNotNull();
		assertThat(row.get("expires_at")).isEqualTo(LocalDateTime.of(2027, 1, 18, 10, 0));
		assertThat(row.get("used_at")).isNull();
	}

	@Test
	void 이메일은_대소문자와_앞뒤_공백을_가리지_않는다() throws Exception {
		this.fixtures.member((builder) -> builder.email("andy@test.dev"));

		login("  Andy@Test.DEV ", TestFixtures.RAW_PASSWORD).andExpect(status().isOk());
	}

	@Test
	void 비밀번호가_틀리면_401_INVALID_CREDENTIALS이고_토큰을_만들지_않는다() throws Exception {
		Member member = this.fixtures.member();

		login(member.getEmail(), "wrong-password1").andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("INVALID_CREDENTIALS"))
			.andExpect(jsonPath("$.error.message").value("이메일 또는 비밀번호가 맞지 않습니다."));
		assertThat(refreshTokenCount()).isZero();
	}

	@Test
	void 없는_이메일도_비밀번호가_틀린_경우와_같은_응답을_준다() throws Exception {
		this.fixtures.member();

		login("nobody@test.dev", TestFixtures.RAW_PASSWORD).andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("INVALID_CREDENTIALS"))
			.andExpect(jsonPath("$.error.message").value("이메일 또는 비밀번호가 맞지 않습니다."));
	}

	@Test
	void 탈퇴한_회원은_원래_이메일과_비밀번호로_로그인할_수_없다() throws Exception {
		Member member = this.fixtures.member();
		this.jdbcTemplate.update("call withdraw_member(?, '2027-01-04 09:00:00')", member.getId());

		login(member.getEmail(), TestFixtures.RAW_PASSWORD).andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("INVALID_CREDENTIALS"));
	}

	@Test
	void 영구_정지된_회원은_비밀번호가_맞아도_403_BANNED_MEMBER이고_토큰을_만들지_않는다() throws Exception {
		Member member = this.fixtures.member();
		this.jdbcTemplate.update("update member set status = 'BANNED' where id = ?", member.getId());

		login(member.getEmail(), TestFixtures.RAW_PASSWORD).andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("BANNED_MEMBER"));
		assertThat(refreshTokenCount()).isZero();
	}

	@Test
	void 영구_정지된_회원도_비밀번호가_틀리면_정지_여부를_알려_주지_않고_401() throws Exception {
		Member member = this.fixtures.member();
		this.jdbcTemplate.update("update member set status = 'BANNED' where id = ?", member.getId());

		login(member.getEmail(), "wrong-password1").andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("INVALID_CREDENTIALS"));
	}

	@Test
	void 기간_제한_중인_회원은_로그인할_수_있다() throws Exception {
		Member member = this.fixtures.member();
		this.jdbcTemplate.update(
				"update member set restricted_until = '2027-01-11 10:00:00', create_restricted_until = '2027-01-11 10:00:00' where id = ?",
				member.getId());

		login(member.getEmail(), TestFixtures.RAW_PASSWORD).andExpect(status().isOk());
	}

	private Integer refreshTokenCount() {
		return this.jdbcTemplate.queryForObject("select count(*) from refresh_token", Integer.class);
	}

	private ResultActions login(String email, String password) throws Exception {
		return this.mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("""
				{"email": "%s", "password": "%s"}""".formatted(email, password)));
	}

	private static String sha256(String value) throws Exception {
		byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
		return HexFormat.of().formatHex(digest);
	}

}
