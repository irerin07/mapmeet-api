package com.mapmeet.api.support;

import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * 통합 테스트가 커밋한 데이터를 매 테스트 뒤 비운다. Flyway 이력과 시드 데이터(category, district)는 남긴다. TRUNCATE(표
 * 14개에 약 0.58초)가 아니라 DELETE(약 3ms)를 쓴다. 그래서 AUTO_INCREMENT는 1부터 다시 시작하지 않으니, 테스트는 ID 값에
 * 기대지 않는다.
 */
public class DatabaseCleaner {

	private static final Set<String> KEEP = Set.of("flyway_schema_history", "category", "district");

	private final JdbcTemplate jdbcTemplate;

	private volatile List<String> tables;

	public DatabaseCleaner(JdbcTemplate jdbcTemplate) {
		this.jdbcTemplate = jdbcTemplate;
	}

	public void clean() {
		this.jdbcTemplate.execute((ConnectionCallback<Void>) (connection) -> {
			try (Statement statement = connection.createStatement()) {
				statement.execute("SET FOREIGN_KEY_CHECKS = 0");
				try {
					for (String table : tables(statement)) {
						statement.execute("DELETE FROM `" + table + "`");
					}
				}
				finally {
					statement.execute("SET FOREIGN_KEY_CHECKS = 1");
				}
			}
			return null;
		});
	}

	private List<String> tables(Statement statement) throws java.sql.SQLException {
		if (this.tables == null) {
			List<String> found = new ArrayList<>();
			try (ResultSet rs = statement.executeQuery("SELECT table_name FROM information_schema.tables"
					+ " WHERE table_schema = DATABASE() AND table_type = 'BASE TABLE'")) {
				while (rs.next()) {
					String name = rs.getString(1);
					if (!KEEP.contains(name)) {
						found.add(name);
					}
				}
			}
			this.tables = List.copyOf(found);
		}
		return this.tables;
	}

}
