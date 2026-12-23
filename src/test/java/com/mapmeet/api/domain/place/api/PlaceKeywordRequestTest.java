package com.mapmeet.api.domain.place.api;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

/** 장소 검색어의 입력 형식: 앞뒤 공백을 빼고 2~50자 */
class PlaceKeywordRequestTest {

	private static ValidatorFactory factory;

	private static Validator validator;

	@BeforeAll
	static void setUp() {
		factory = Validation.buildDefaultValidatorFactory();
		validator = factory.getValidator();
	}

	@AfterAll
	static void tearDown() {
		factory.close();
	}

	@ParameterizedTest
	@ValueSource(strings = { "카페", "  카페  ", "강남 역" })
	void 두_글자_이상이면_통과한다(String keyword) {
		assertThat(isValid(keyword)).isTrue();
	}

	@ParameterizedTest
	@NullSource
	@ValueSource(strings = { "", "   ", "역", " 역 ", "\u00a0\u00a0", "\u00a0역" })
	void 앞뒤_공백을_빼고_두_글자가_안_되면_거부한다(String keyword) {
		assertThat(isValid(keyword)).isFalse();
	}

	@Test
	void 앞뒤_공백을_빼고_50자까지_받는다() {
		assertThat(isValid(" " + "가".repeat(50) + " ")).isTrue();
		assertThat(isValid("가".repeat(51))).isFalse();
	}

	private static boolean isValid(String keyword) {
		return validator.validate(new PlaceKeywordRequest(keyword)).isEmpty();
	}

}
