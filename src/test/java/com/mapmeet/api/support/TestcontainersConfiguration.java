package com.mapmeet.api.support;

import org.testcontainers.mysql.MySQLContainer;
import org.testcontainers.utility.DockerImageName;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;

/**
 * 테스트용 MySQL 8.4. 운영과 같은 utf8mb4 설정을 쓰고, 트리거·프로시저 생성을 허용한다. 컨테이너는 static 하나라서 테스트 컨텍스트가
 * 여러 개여도 JVM당 한 번만 뜬다.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

	static final MySQLContainer MYSQL = new MySQLContainer(DockerImageName.parse("mysql:8.4")).withCommand(
			"--character-set-server=utf8mb4", "--collation-server=utf8mb4_0900_ai_ci",
			"--log-bin-trust-function-creators=1");

	@Bean
	@ServiceConnection
	MySQLContainer mysqlContainer() {
		return MYSQL;
	}

}
