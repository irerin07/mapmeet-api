package com.mapmeet.api.domain.member.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import com.jayway.jsonpath.JsonPath;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.global.security.JwtTokenProvider;
import com.mapmeet.api.support.IntegrationTestSupport;
import com.mapmeet.api.support.TestFixtures;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;

/**
 * 리프레시 토큰 재발급(회전). 기준 시각은 TestClock 기본값 2027-01-04 10:00, 리프레시 토큰 만료는 14일.
 */
class TokenRefreshApiTest extends IntegrationTestSupport {

	@Autowired
	JwtTokenProvider jwtTokenProvider;

	@Autowired
	JdbcTemplate jdbcTemplate;

	@Test
	void 유효한_리프레시_토큰이면_같은_묶음에_새_토큰을_주고_만료를_다시_14일로_잡고_옛_토큰은_사용됨이_된다() throws Exception {
		Member member = this.fixtures.member();
		String oldToken = loginRefreshToken(member);
		this.clock.advance(Duration.ofDays(1));

		String body = refresh(oldToken).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
		String accessToken = JsonPath.read(body, "$.data.accessToken");
		String newToken = JsonPath.read(body, "$.data.refreshToken");

		assertThat(newToken).isNotEqualTo(oldToken);
		assertThat(this.jwtTokenProvider.authenticate(accessToken).orElseThrow().getPrincipal())
			.isEqualTo(member.getId());
		Map<String, Object> oldRow = row(oldToken);
		Map<String, Object> newRow = row(newToken);
		assertThat(oldRow.get("used_at")).isEqualTo(LocalDateTime.of(2027, 1, 5, 10, 0));
		assertThat(newRow.get("family_id")).isEqualTo(oldRow.get("family_id"));
		assertThat(newRow.get("member_id")).isEqualTo(member.getId());
		assertThat(newRow.get("expires_at")).isEqualTo(LocalDateTime.of(2027, 1, 19, 10, 0));
		assertThat(newRow.get("used_at")).isNull();
	}

	@Test
	void 만료_1분_전에는_재발급된다() throws Exception {
		String token = loginRefreshToken(this.fixtures.member());
		this.clock.set(LocalDateTime.of(2027, 1, 18, 9, 59));

		refresh(token).andExpect(status().isOk());
	}

	@Test
	void 만료_시각이_되면_401_INVALID_REFRESH_TOKEN() throws Exception {
		String token = loginRefreshToken(this.fixtures.member());
		this.clock.set(LocalDateTime.of(2027, 1, 18, 10, 0));

		refresh(token).andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("INVALID_REFRESH_TOKEN"));
	}

	@Test
	void DB에_없는_리프레시_토큰이면_401_INVALID_REFRESH_TOKEN() throws Exception {
		loginRefreshToken(this.fixtures.member());

		refresh("forged-token").andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("INVALID_REFRESH_TOKEN"));
	}

	@Test
	void 이미_쓴_토큰이_다시_오면_401이고_그_묶음의_토큰을_모두_지워_최신_토큰도_쓸_수_없다() throws Exception {
		Member member = this.fixtures.member();
		String first = loginRefreshToken(member);
		String latest = refreshToken(refresh(first));
		Object familyId = row(latest).get("family_id");

		refresh(first).andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("INVALID_REFRESH_TOKEN"));

		assertThat(this.jdbcTemplate.queryForObject("select count(*) from refresh_token where family_id = ?",
				Integer.class, familyId))
			.isZero();
		refresh(latest).andExpect(status().isUnauthorized());
	}

	@Test
	void 재사용을_감지해도_다른_로그인_묶음은_그대로_쓸_수_있다() throws Exception {
		Member member = this.fixtures.member();
		String phone = loginRefreshToken(member);
		String tablet = loginRefreshToken(member);
		refresh(phone).andExpect(status().isOk());

		refresh(phone).andExpect(status().isUnauthorized());

		refresh(tablet).andExpect(status().isOk());
	}

	@Test
	void 로그인한_뒤_영구_정지되면_재발급하지_않고_403_BANNED_MEMBER() throws Exception {
		Member member = this.fixtures.member();
		String token = loginRefreshToken(member);
		this.jdbcTemplate.update("update member set status = 'BANNED' where id = ?", member.getId());

		refresh(token).andExpect(status().isForbidden()).andExpect(jsonPath("$.error.code").value("BANNED_MEMBER"));
	}

	@Test
	void 로그인한_뒤_탈퇴하면_리프레시_토큰이_지워져_401() throws Exception {
		Member member = this.fixtures.member();
		String token = loginRefreshToken(member);
		this.jdbcTemplate.update("call withdraw_member(?, '2027-01-04 11:00:00')", member.getId());

		refresh(token).andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("INVALID_REFRESH_TOKEN"));
	}

	@Test
	void 리프레시_토큰이_발급_길이_43자를_넘으면_400() throws Exception {
		refresh("a".repeat(44)).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"));
	}

	@Test
	void 리프레시_토큰이_43자면_형식_검증을_통과한다() throws Exception {
		refresh("a".repeat(43)).andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("INVALID_REFRESH_TOKEN"));
	}

	/**
	 * 두 요청이 겹치면 늦은 쪽은 조건부 UPDATE가 0건이라 재사용으로, 겹치지 않으면 used_at을 보고 재사용으로 처리된다. 어느 순서든 결과는
	 * "하나는 200, 하나는 401, 묶음 토큰 0개"로 같다. 겹칠 기회를 늘리려고 여러 번 반복한다.
	 */
	@Test
	void 같은_토큰으로_동시에_재발급하면_한쪽만_성공하고_그_묶음은_모두_무효가_된다() throws Exception {
		ExecutorService executor = Executors.newFixedThreadPool(2);
		try {
			for (int round = 0; round < 5; round++) {
				String token = loginRefreshToken(this.fixtures.member());
				Object familyId = row(token).get("family_id");
				CountDownLatch start = new CountDownLatch(1);
				Callable<Integer> request = () -> {
					start.await();
					return refresh(token).andReturn().getResponse().getStatus();
				};

				Future<Integer> first = executor.submit(request);
				Future<Integer> second = executor.submit(request);
				start.countDown();

				assertThat(List.of(first.get(10, TimeUnit.SECONDS), second.get(10, TimeUnit.SECONDS)))
					.containsExactlyInAnyOrder(200, 401);
				assertThat(this.jdbcTemplate.queryForObject("select count(*) from refresh_token where family_id = ?",
						Integer.class, familyId))
					.isZero();
			}
		}
		finally {
			executor.shutdownNow();
		}
	}

	private String refreshToken(ResultActions result) throws Exception {
		String body = result.andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
		return JsonPath.read(body, "$.data.refreshToken");
	}

	private String loginRefreshToken(Member member) throws Exception {
		String body = this.mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("""
				{"email": "%s", "password": "%s"}""".formatted(member.getEmail(), TestFixtures.RAW_PASSWORD)))
			.andExpect(status().isOk())
			.andReturn()
			.getResponse()
			.getContentAsString();
		return JsonPath.read(body, "$.data.refreshToken");
	}

	private ResultActions refresh(String refreshToken) throws Exception {
		return this.mockMvc.perform(post("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON).content("""
				{"refreshToken": "%s"}""".formatted(refreshToken)));
	}

	private Map<String, Object> row(String refreshToken) throws Exception {
		return this.jdbcTemplate.queryForMap("select * from refresh_token where token_hash = ?", sha256(refreshToken));
	}

	private static String sha256(String value) throws Exception {
		byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
		return HexFormat.of().formatHex(digest);
	}

}
