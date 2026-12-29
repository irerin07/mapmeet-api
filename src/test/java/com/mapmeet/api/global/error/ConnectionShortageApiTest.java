package com.mapmeet.api.global.error;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import javax.sql.DataSource;

import com.jayway.jsonpath.JsonPath;
import com.mapmeet.api.support.IntegrationTestSupport;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpServletResponse;

/** 다른 요청이 DB 연결을 모두 쓰고 있어도 오래 붙잡지 않고, 잠시 뒤 다시 보내면 된다고 알린다 */
class ConnectionShortageApiTest extends IntegrationTestSupport {

	@Autowired
	DataSource dataSource;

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

}
