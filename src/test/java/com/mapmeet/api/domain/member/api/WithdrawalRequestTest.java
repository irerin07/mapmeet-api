package com.mapmeet.api.domain.member.api;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** 탈퇴 입력 검사. 오류 응답의 모양은 WithdrawalApiTest가 맡는다 */
class WithdrawalRequestTest {

	private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

	@ParameterizedTest
	@CsvSource({ "1, true", "64, true", "65, false" })
	void 비밀번호는_64자까지_받는다(int length, boolean valid) {
		assertThat(this.validator.validate(new WithdrawalRequest("a".repeat(length))).isEmpty()).isEqualTo(valid);
	}

}
