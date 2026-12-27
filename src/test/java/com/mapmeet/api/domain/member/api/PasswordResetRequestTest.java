package com.mapmeet.api.domain.member.api;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** 새 비밀번호 형식은 가입과 같다: 10~64자, 영문과 숫자를 1자 이상씩 */
class PasswordResetRequestTest {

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
	@ValueSource(strings = { "abcdefghi1", "a1!@#$%^&*",
			"abcdefghij1234567890abcdefghij1234567890abcdefghij1234567890abc1" })
	void 영문과_숫자를_포함한_10자에서_64자_비밀번호는_통과한다(String newPassword) {
		assertThat(validator.validate(new PasswordResetRequest("mock-id", newPassword))).isEmpty();
	}

	@ParameterizedTest
	@ValueSource(strings = { "abcdefgh1", "abcdefghij1234567890abcdefghij1234567890abcdefghij1234567890abcd1",
			"abcdefghij", "1234567890", "abcde 12345" })
	void 길이가_맞지_않거나_영문_숫자가_없거나_공백이_있으면_거부한다(String newPassword) {
		assertThat(validator.validate(new PasswordResetRequest("mock-id", newPassword)))
			.extracting((violation) -> violation.getPropertyPath().toString())
			.containsExactly("newPassword");
	}

}
