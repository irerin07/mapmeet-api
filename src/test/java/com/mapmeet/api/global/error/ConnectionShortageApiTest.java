package com.mapmeet.api.global.error;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import javax.sql.DataSource;

import com.jayway.jsonpath.JsonPath;
import com.mapmeet.api.global.security.JwtTokenProvider;
import com.mapmeet.api.support.IntegrationTestSupport;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;

/** 다른 요청이 DB 연결을 모두 쓰고 있어도 오래 붙잡지 않고, 잠시 뒤 다시 보내면 된다고 알린다 */
class ConnectionShortageApiTest extends IntegrationTestSupport {

	@Autowired
	DataSource dataSource;

	@Autowired
	JwtTokenProvider jwtTokenProvider;

	private final List<Connection> held = new ArrayList<>();

	@BeforeEach
	void holdAllConnections() throws SQLException {
		int poolSize = this.dataSource.unwrap(HikariDataSource.class).getMaximumPoolSize();
		for (int i = 0; i < poolSize; i++) {
			this.held.add(this.dataSource.getConnection());
		}
	}

	@AfterEach
	void releaseConnections() throws SQLException {
		for (Connection connection : this.held) {
			connection.close();
		}
	}

	@Test
	void DB_연결을_5초_안에_얻지_못하면_503_SERVER_BUSY() throws Exception {
		long startedAt = System.nanoTime();
		MockHttpServletResponse response = this.mockMvc.perform(get("/api/categories")).andReturn().getResponse();
		long elapsedMillis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAt);

		assertThat(response.getStatus()).isEqualTo(503);
		assertThat(JsonPath.<String>read(response.getContentAsString(), "$.error.code")).isEqualTo("SERVER_BUSY");
		assertThat(elapsedMillis).isBetween(4_500L, 8_000L);
	}

	/** 로그인은 회원을 트랜잭션 밖에서 조회해, 연결을 얻지 못하면 다른 예외가 난다 */
	@Test
	void 트랜잭션_밖에서_조회하는_로그인도_DB_연결을_얻지_못하면_503_SERVER_BUSY() throws Exception {
		MockHttpServletResponse response = this.mockMvc
			.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("""
					{"email": "andy@test.dev", "password": "password1234"}"""))
			.andReturn()
			.getResponse();

		assertThat(response.getStatus()).isEqualTo(503);
		assertThat(JsonPath.<String>read(response.getContentAsString(), "$.error.code")).isEqualTo("SERVER_BUSY");
	}

	/** 토큰이 있으면 컨트롤러에 오기 전에 회원 상태부터 조회한다. 거기서 실패해도 같은 오류여야 한다 */
	@Test
	void 회원_상태를_확인하다_DB_연결을_얻지_못해도_503_SERVER_BUSY() throws Exception {
		String token = this.jwtTokenProvider.createAccessToken(1L, "USER");

		MockHttpServletResponse response = this.mockMvc
			.perform(get("/api/me/meetings").header("Authorization", "Bearer " + token))
			.andReturn()
			.getResponse();

		assertThat(response.getStatus()).isEqualTo(503);
		assertThat(JsonPath.<String>read(response.getContentAsString(), "$.error.code")).isEqualTo("SERVER_BUSY");
	}

}
