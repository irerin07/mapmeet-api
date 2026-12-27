package com.mapmeet.api.domain.meeting.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** 참가자 없는 모임을 최근 24시간 안에 3번 취소하면 마지막 취소부터 24시간 동안 모임을 만들 수 없다 */
class RecentCancelsTest {

	private static final LocalDateTime LAST_CANCELED_AT = LocalDateTime.of(2027, 1, 4, 10, 0);

	@Test
	void 두_번까지는_개설을_막지_않는다() {
		assertThat(new RecentCancels(2, LAST_CANCELED_AT).createRestrictedUntil()).isEmpty();
	}

	/** 이미 열어 둔 모임을 더 취소하면 금지 기간도 마지막 취소부터 다시 센다 */
	@ParameterizedTest
	@ValueSource(longs = { 3, 4 })
	void 세_번부터는_마지막_취소에서_24시간_뒤까지_막는다(long count) {
		assertThat(new RecentCancels(count, LAST_CANCELED_AT).createRestrictedUntil())
			.contains(LAST_CANCELED_AT.plusHours(24));
	}

}
