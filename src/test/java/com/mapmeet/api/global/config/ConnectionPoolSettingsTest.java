package com.mapmeet.api.global.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.SQLException;

import javax.sql.DataSource;

import com.mapmeet.api.support.IntegrationTestSupport;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;

/** 응답 없는 연결 하나를 확인하느라 기다리는 한도를 다 쓰면, 멀쩡한 연결이 남아 있어도 요청이 실패한다 */
class ConnectionPoolSettingsTest extends IntegrationTestSupport {

	@Autowired
	DataSource dataSource;

	@Test
	void 연결을_확인하는_한도는_연결을_기다리는_한도보다_짧다() throws SQLException {
		HikariDataSource pool = this.dataSource.unwrap(HikariDataSource.class);

		assertThat(pool.getValidationTimeout()).isLessThan(pool.getConnectionTimeout());
	}

}
