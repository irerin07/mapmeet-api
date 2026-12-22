package com.mapmeet.api.support;

import java.util.Map;
import java.util.concurrent.CompletableFuture;

import org.testcontainers.lifecycle.Startables;
import org.testcontainers.mysql.MySQLContainer;
import org.testcontainers.utility.DockerImageName;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;

/**
 * 테스트용 MySQL 8.4. 운영과 같은 utf8mb4 설정을 쓰고, 트리거·프로시저 생성을 허용한다. 컨테이너는 static 하나라서 테스트 컨텍스트가
 * 여러 개여도 JVM당 한 번만 뜬다.
 * <p>
 * 데이터는 테스트가 끝나면 버리므로 빨리 뜨도록 메모리(tmpfs)에 두고, 장애 복구용 기록(binlog, doublewrite, 커밋마다 디스크에 쓰기)과
 * 성능 통계(performance_schema), 시간대 표 적재를 끈다. 그래서 SQL에서 이름으로 된 시간대(CONVERT_TZ의 'Asia/Seoul'
 * 등)는 쓸 수 없다.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

	static final MySQLContainer MYSQL = new MySQLContainer(DockerImageName.parse("mysql:8.4"))
		.withCommand("--character-set-server=utf8mb4", "--collation-server=utf8mb4_0900_ai_ci",
				"--log-bin-trust-function-creators=1", "--skip-log-bin", "--innodb-flush-log-at-trx-commit=0",
				"--innodb-doublewrite=OFF", "--performance-schema=OFF")
		.withTmpFs(Map.of("/var/lib/mysql", "rw"))
		.withEnv("MYSQL_INITDB_SKIP_TZINFO", "1");

	private static CompletableFuture<Void> started;

	/** 컨테이너를 뒤에서 띄우기 시작한다. 여러 번 불러도 한 번만 띄운다 */
	static synchronized CompletableFuture<Void> startInBackground() {
		if (started == null) {
			started = Startables.deepStart(MYSQL);
		}

		return started;
	}

	@Bean
	@ServiceConnection
	MySQLContainer mysqlContainer() {
		startInBackground().join();

		return MYSQL;
	}

}
