package com.mapmeet.api.domain.meeting.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** 참가자의 동의를 받아 최근 30일 안에 3번 취소하면 마지막 취소부터 7일 동안 모임을 만들 수 없다 */
class RecentAgreedCancelsTest {

	private static final LocalDateTime LAST_CANCELED_AT = LocalDateTime.of(2027, 1, 4, 10, 0);

	@Test
	void 두_번까지는_개설을_막지_않는다() {
		assertThat(new RecentAgreedCancels(2, LAST_CANCELED_AT).createRestrictedUntil()).isEmpty();
	}

	@ParameterizedTest
	@ValueSource(longs = { 3, 4 })
	void 세_번부터는_마지막_취소에서_7일_뒤까지_막는다(long count) {
		assertThat(new RecentAgreedCancels(count, LAST_CANCELED_AT).createRestrictedUntil())
			.contains(LAST_CANCELED_AT.plusDays(7));
	}

}
