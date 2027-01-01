package com.mapmeet.api.global.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.time.LocalDate;
import java.time.LocalDateTime;

import com.mapmeet.api.global.common.Gender;
import com.mapmeet.api.support.IntegrationTestSupport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.DatabindException;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.beans.factory.annotation.Autowired;

/** 형식이 틀린 값을 비슷한 다른 값으로 바꿔 읽지 않는다. 요청 본문을 읽는 앱의 JsonMapper를 그대로 쓴다 */
class StrictJsonTest extends IntegrationTestSupport {

	@Autowired
	private JsonMapper jsonMapper;

	/** 숫자는 1970-01-01부터 센 날수로, 시각이 붙은 값은 시각을 버리고 읽혔다 */
	@ParameterizedTest
	@ValueSource(strings = { "9000", "\"1990-01-01T23:00:00Z\"", "\"1990-01-01T23:00:00\"" })
	void 날짜_자리의_숫자와_시각은_읽지_않는다(String json) {
		assertRejected(json, LocalDate.class);
	}

	/** 숫자는 enum에 적힌 순서로 읽혔다 (0은 MALE) */
	@ParameterizedTest
	@ValueSource(strings = { "0", "\"0\"" })
	void enum_자리의_숫자는_읽지_않는다(String json) {
		assertRejected(json, Gender.class);
	}

	/** 소수점 아래를 버리고 읽혔다 */
	@ParameterizedTest
	@ValueSource(classes = { Integer.class, Long.class })
	void 정수_자리의_소수는_읽지_않는다(Class<?> type) {
		assertRejected("4.9", type);
	}

	/** 빈 문자열은 null로 읽혀, 정원을 잘못 보낸 모임이 정원 제한 없는 모임이 됐다 */
	@ParameterizedTest
	@ValueSource(strings = { "\"\"", "\" \"", "\"4\"" })
	void 정수_자리의_문자열은_읽지_않는다(String json) {
		assertRejected(json, Integer.class);
	}

	/** 이모지 하나는 두 조각으로 나뉘어 있고, 한 조각만 있으면 DB에 '?'로 저장된다 */
	@ParameterizedTest
	@ValueSource(strings = { "\"\\ud83d\"", "\"\\ude00\"", "\"\\ude00\\ud83d\"", "\"저녁 \\ud83d 모임\"" })
	void 짝이_깨진_이모지가_든_문자열은_읽지_않는다(String json) {
		assertRejected(json, String.class);
	}

	@Test
	void 온전한_이모지는_그대로_읽는다() {
		assertThat(this.jsonMapper.readValue("\"저녁 \\ud83d\\ude00\"", String.class)).isEqualTo("저녁 😀");
	}

	/** 제목 자리의 123이 "123"으로 저장됐다 */
	@ParameterizedTest
	@ValueSource(strings = { "123", "1.5", "true" })
	void 문자열_자리의_숫자와_불리언은_읽지_않는다(String json) {
		assertRejected(json, String.class);
	}

	/** 시각 배열은 초의 소수점 아래를 버리고 읽혔다 */
	@Test
	void 날짜와_시각_자리의_배열은_읽지_않는다() {
		assertRejected("[1990,1,1]", LocalDate.class);
		assertRejected("[2027,1,10,19,0,0.9]", LocalDateTime.class);
	}

	@Test
	void 문서에_적힌_날짜와_시각은_그대로_읽는다() {
		assertThat(this.jsonMapper.readValue("\"1990-01-01\"", LocalDate.class)).isEqualTo(LocalDate.of(1990, 1, 1));
		assertThat(this.jsonMapper.readValue("\"2027-01-10T19:00:00\"", LocalDateTime.class))
			.isEqualTo(LocalDateTime.of(2027, 1, 10, 19, 0));
	}

	private void assertRejected(String json, Class<?> type) {
		assertThatExceptionOfType(DatabindException.class).isThrownBy(() -> this.jsonMapper.readValue(json, type));
	}

}
