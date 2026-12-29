package com.mapmeet.api.global.error;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.SQLRecoverableException;

import org.hibernate.exception.JDBCConnectionException;
import org.junit.jupiter.api.Test;

import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.ResponseEntity;

/** 연결을 얻은 뒤 쿼리 도중 끊기면 이미 저장됐을 수 있다. 503은 그대로 다시 보내라는 뜻이라 쓰지 않는다 */
class ConnectionLostTest {

	@Test
	void 쿼리_도중_연결이_끊기면_503이_아니라_500_INTERNAL_ERROR() {
		// MySQL 드라이버의 CommunicationsException이 SQLRecoverableException을 상속한다
		SQLRecoverableException lost = new SQLRecoverableException("Communications link failure", "08S01");
		DataAccessResourceFailureException ex = new DataAccessResourceFailureException("쿼리 실패",
				new JDBCConnectionException("쿼리 실패", lost));

		ResponseEntity<ErrorResponse> response = new GlobalExceptionHandler().handleConnectionShortage(ex);

		assertThat(response.getStatusCode().value()).isEqualTo(500);
	}

}
