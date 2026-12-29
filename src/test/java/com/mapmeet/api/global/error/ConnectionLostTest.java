package com.mapmeet.api.global.error;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.SQLException;
import java.sql.SQLRecoverableException;

import org.hibernate.exception.JDBCConnectionException;
import org.junit.jupiter.api.Test;

import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.CannotCreateTransactionException;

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

	@Test
	void 연결_대기와_상관없는_DB_자원_오류는_500_INTERNAL_ERROR() {
		DataAccessResourceFailureException ex = new DataAccessResourceFailureException("쿼리 실패",
				new SQLException("Out of resources"));

		ResponseEntity<ErrorResponse> response = new GlobalExceptionHandler().handleConnectionShortage(ex);

		assertThat(response.getStatusCode().value()).isEqualTo(500);
		assertThat(response.getBody()).isEqualTo(ErrorResponse.of(ErrorCode.INTERNAL_ERROR));
	}

	/** 아직 아무 쿼리도 실행하지 않았으므로 그대로 다시 보내도 된다 */
	@Test
	void 트랜잭션을_시작하다_연결이_끊기면_503_SERVER_BUSY() {
		CannotCreateTransactionException ex = new CannotCreateTransactionException("시작 실패",
				new SQLRecoverableException("Communications link failure", "08S01"));

		ResponseEntity<ErrorResponse> response = new GlobalExceptionHandler().handleConnectionShortage(ex);

		assertThat(response.getStatusCode().value()).isEqualTo(503);
		assertThat(response.getBody()).isEqualTo(ErrorResponse.of(ErrorCode.SERVER_BUSY));
	}

}
