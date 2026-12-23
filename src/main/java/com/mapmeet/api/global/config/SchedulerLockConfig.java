package com.mapmeet.api.global.config;

import net.javacrumbs.shedlock.core.LockProvider;
import net.javacrumbs.shedlock.provider.jdbctemplate.JdbcTemplateLockProvider;
import net.javacrumbs.shedlock.spring.annotation.EnableSchedulerLock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * 주기 작업이 서버 여러 대에서 동시에 돌지 않게 하는 잠금 (shedlock 표). 작업 메서드에 @SchedulerLock을 붙이면 적용된다. 잠금은
 * lockAtMostFor가 지나면 풀리므로, 작업은 두 번 돌아도 결과가 같게 만든다.
 */
@Configuration(proxyBeanMethods = false)
@EnableSchedulerLock(defaultLockAtMostFor = "10m")
public class SchedulerLockConfig {

	/** 서버마다 시계가 달라도 어긋나지 않게 DB 시각으로 잠근다 */
	@Bean
	LockProvider lockProvider(JdbcTemplate jdbcTemplate) {
		return new JdbcTemplateLockProvider(
				JdbcTemplateLockProvider.Configuration.builder().withJdbcTemplate(jdbcTemplate).usingDbTime().build());
	}

}
