package com.mapmeet.api.global.error;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Size;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** message를 적지 않은 검사가 쓰는 공용 문구 (ValidationMessages.properties) */
class ValidationMessagesTest {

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

	@Test
	void 필수값이_없으면_필수_입력값이라고_알린다() {
		record Request(@NotNull Long placeId) {
		}

		assertThat(messages(new Request(null))).containsExactly("필수 입력값입니다.");
	}

	@Test
	void 길이를_넘으면_몇_자까지인지_알린다() {
		record Request(@Size(max = 50) String realName) {
		}

		assertThat(messages(new Request("가".repeat(51)))).containsExactly("50자까지 입력해 주세요.");
	}

	@Test
	void 과거가_아닌_날짜면_오늘보다_앞선_날짜를_입력하라고_알린다() {
		record Request(@Past LocalDate birthDate) {
		}

		assertThat(messages(new Request(LocalDate.of(9999, 12, 31)))).containsExactly("오늘보다 앞선 날짜를 입력해 주세요.");
	}

	@Test
	void 이메일_형식이_틀리면_이메일_형식으로_입력하라고_알린다() {
		record Request(@Email String email) {
		}

		assertThat(messages(new Request("andy"))).containsExactly("이메일 형식으로 입력해 주세요.");
	}

	private static List<String> messages(Object request) {
		return validator.validate(request).stream().map(ConstraintViolation::getMessage).toList();
	}

}
