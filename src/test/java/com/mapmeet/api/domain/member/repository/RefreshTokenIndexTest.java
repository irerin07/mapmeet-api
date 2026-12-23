package com.mapmeet.api.domain.member.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import com.mapmeet.api.support.RepositoryTestSupport;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * 만료 토큰을 지울 때 인덱스가 없으면 MySQL이 표 전체를 훑으며 모든 행을 잠가, 그동안 로그인·재발급(토큰 저장)이 기다린다.
 */
class RefreshTokenIndexTest extends RepositoryTestSupport {

	@Autowired
	JdbcTemplate jdbcTemplate;

	@Test
	void 만료_시각으로_시작하는_인덱스가_있다() {
		List<String> leadingColumns = this.jdbcTemplate
			.queryForList("SELECT column_name FROM information_schema.statistics WHERE table_schema = DATABASE()"
					+ " AND table_name = 'refresh_token' AND seq_in_index = 1", String.class);

		assertThat(leadingColumns).contains("expires_at");
	}

}
