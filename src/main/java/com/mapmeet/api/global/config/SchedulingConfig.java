package com.mapmeet.api.global.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 주기 작업(@Scheduled)을 켠다. 테스트처럼 작업이 저절로 돌면 안 되는 곳은 mapmeet.scheduling.enabled=false로 끈다.
 * 여러 서버의 중복 실행은 SchedulerLockConfig가 막는다.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnBooleanProperty(name = "mapmeet.scheduling.enabled", matchIfMissing = true)
@EnableScheduling
public class SchedulingConfig {

}
