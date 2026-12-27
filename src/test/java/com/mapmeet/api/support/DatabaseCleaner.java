package com.mapmeet.api.support;

import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * 통합 테스트가 커밋한 데이터를 매 테스트 뒤 비운다. Flyway 이력과 시드 데이터(category, district, province)는 남긴다.
 * TRUNCATE(표 14개에 약 0.58초)가 아니라 DELETE를 쓴다. 그래서 AUTO_INCREMENT는 1부터 다시 시작하지 않으니, 테스트는 ID
 * 값에 기대지 않는다. 시간은 대부분 DB와 주고받는 횟수에서 나오므로, 데이터가 있는 표를 쿼리 하나로 찾아 그 표만 지운다. 잠금 표(shedlock)는
 * 행을 지우지 않고 잠금만 푼다. ShedLock이 만든 행을 기억해 두어, 지우면 다음 테스트에서 작업이 돌지 않는다.
 */
public class DatabaseCleaner {

	private static final Set<String> KEEP = Set.of("flyway_schema_history", "category", "district", "province");

	private static final String LOCK_TABLE = "shedlock";

	private final JdbcTemplate jdbcTemplate;

	private volatile List<String> tables;

	public DatabaseCleaner(JdbcTemplate jdbcTemplate) {
		this.jdbcTemplate = jdbcTemplate;
	}

	public void clean() {
		this.jdbcTemplate.execute((ConnectionCallback<Void>) (connection) -> {
			try (Statement statement = connection.createStatement()) {
				List<String> filled = filledTables(statement);
				if (filled.isEmpty()) {
					return null;
				}

				statement.execute("SET FOREIGN_KEY_CHECKS = 0");
				try {
					for (String table : filled) {
						statement.execute(cleanSql(table));
					}
				}
				finally {
					statement.execute("SET FOREIGN_KEY_CHECKS = 1");
				}
			}
			return null;
		});
	}

	private static String cleanSql(String table) {
		return table.equals(LOCK_TABLE) ? "UPDATE `" + table + "` SET lock_until = '2000-01-01'"
				: "DELETE FROM `" + table + "`";
	}

	/** 행이 하나라도 있는 표만 고른다 */
	private List<String> filledTables(Statement statement) throws java.sql.SQLException {
		String query = tables(statement).stream()
			.map((table) -> "SELECT '" + table + "' FROM DUAL WHERE EXISTS (SELECT 1 FROM `" + table + "`)")
			.collect(Collectors.joining(" UNION ALL "));

		List<String> filled = new ArrayList<>();
		try (ResultSet rs = statement.executeQuery(query)) {
			while (rs.next()) {
				filled.add(rs.getString(1));
			}
		}

		return filled;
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
