package com.mapmeet.api.config;

import java.time.Clock;
import java.time.ZoneId;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 업무 시각의 기준. 마감·체크인·노쇼 판정·제재 기간처럼 규칙에 쓰는 "지금"은 모두 이 Clock에서 가져온다. 테스트는 TestClock으로 바꿔 시간을
 * 고정하거나 앞으로 돌린다.
 */
@Configuration(proxyBeanMethods = false)
public class ClockConfig {

	public static final ZoneId ZONE = ZoneId.of("Asia/Seoul");

	@Bean
	Clock clock() {
		return Clock.system(ZONE);
	}

}
