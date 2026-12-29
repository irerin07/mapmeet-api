package com.mapmeet.api.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;

import org.awaitility.Awaitility;

/**
 * 요청이 DB 잠금 앞에서 멈췄는지 본다. 정해진 시간만 쉬면 요청이 아직 오지 않았는데도 겹친 줄 알고 넘어간다.
 */
public final class LockWaits {

	private LockWaits() {
	}

	/** 이 문구로 시작하는 SQL이 정확히 count개 잠금을 기다릴 때까지 기다린다. 10초 안에 안 되면 실패한다 */
	public static void awaitCount(String sqlPrefix, int count) {
		Awaitility.await()
			.atMost(Duration.ofSeconds(10))
			.pollInterval(Duration.ofMillis(200))
			.untilAsserted(() -> assertThat(count(sqlPrefix)).as("잠금을 기다리는 '%s'", sqlPrefix).isEqualTo(count));
	}

	/** innodb_trx는 PROCESS 권한이 있어야 보이므로 테스트 계정이 아니라 root로 읽는다 */
	private static int count(String sqlPrefix) throws SQLException {
		try (Connection connection = DriverManager.getConnection(TestcontainersConfiguration.MYSQL.getJdbcUrl(), "root",
				TestcontainersConfiguration.MYSQL.getPassword());
				PreparedStatement statement = connection.prepareStatement("""
						select count(*) from information_schema.innodb_trx
						where trx_state = 'LOCK WAIT' and trx_query like concat(?, '%')
						""")) {
			statement.setString(1, sqlPrefix);
			try (ResultSet result = statement.executeQuery()) {
				result.next();

				return result.getInt(1);
			}
		}
	}

}
