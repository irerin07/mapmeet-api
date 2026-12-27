package com.mapmeet.api.support;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

import com.mapmeet.api.global.config.ClockConfig;

/**
 * 테스트용 시계. 기본값은 2027-01-04(월) 10:00 KST로 고정되어 있고, 테스트마다 reset된다. 마감·체크인·제재 기간 같은 시간 규칙은
 * set/advance로 시간을 옮겨 검증한다. 주의: created_at 같은 감사 컬럼(@CreationTimestamp)은 이 시계가 아니라 실제 시각을
 * 쓴다.
 */
public class TestClock extends Clock {

	public static final LocalDateTime DEFAULT_NOW = LocalDateTime.of(2027, 1, 4, 10, 0);

	private final ZoneId zone = ClockConfig.ZONE;

	private volatile Instant instant;

	public TestClock() {
		reset();
	}

	public void reset() {
		set(DEFAULT_NOW);
	}

	public void set(LocalDateTime now) {
		this.instant = now.atZone(this.zone).toInstant();
	}

	public void advance(Duration duration) {
		this.instant = this.instant.plus(duration);
	}

	public LocalDateTime now() {
		return LocalDateTime.ofInstant(this.instant, this.zone);
	}

	@Override
	public Instant instant() {
		return this.instant;
	}

	@Override
	public ZoneId getZone() {
		return this.zone;
	}

	@Override
	public Clock withZone(ZoneId zone) {
		return Clock.fixed(this.instant, zone);
	}

}
