package com.mapmeet.api.domain.member.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;

import com.mapmeet.api.domain.member.domain.AgreementType;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** 가입 요청의 입력 형식. 비밀번호 10~64자(영문+숫자 필수, 공백·한글 불가), 닉네임 2~12자(한글·영문·숫자), 이메일 255자까지 */
class SignupRequestTest {

	/** 64자 (애너테이션 값으로 쓰려면 컴파일 시점 상수여야 해서 그대로 적는다) */
	private static final String LONGEST_PASSWORD = "abcdefghij" + "abcdefghij" + "abcdefghij" + "abcdefghij"
			+ "abcdefghij" + "abcdefghij" + "abc1";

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
	@ValueSource(strings = { "password12", LONGEST_PASSWORD, "p@ss!word#1" })
	void 비밀번호는_10자부터_64자까지_특수문자를_섞어_쓸_수_있다(String password) {
		assertThat(violatedFields(withPassword(password))).isEmpty();
	}

	@ParameterizedTest
	@ValueSource(
			strings = { "password1", LONGEST_PASSWORD + "b", "abcdefghij", "1234567890", "password 123", "비밀번호abc123" })
	void 비밀번호_규칙에_맞지_않으면_거부한다(String password) {
		assertThat(violatedFields(withPassword(password))).containsExactly("password");
	}

	@ParameterizedTest
	@ValueSource(strings = { "가나", "가나다라마바사아자차카타", "Andy앤디2" })
	void 닉네임은_한글_영문_숫자로_2자부터_12자까지_쓸_수_있다(String nickname) {
		assertThat(violatedFields(withNickname(nickname))).isEmpty();
	}

	@ParameterizedTest
	@ValueSource(strings = { "가", "가나다라마바사아자차카타파", "앤 디", "앤디!", "ㄱㄴ" })
	void 닉네임_규칙에_맞지_않으면_거부한다(String nickname) {
		assertThat(violatedFields(withNickname(nickname))).containsExactly("nickname");
	}

	@Test
	void 이메일은_255자까지_쓸_수_있다() {
		assertThat(violatedFields(withEmail(emailOfLength(255)))).isEmpty();
	}

	@Test
	void 이메일이_256자면_거부한다() {
		assertThat(violatedFields(withEmail(emailOfLength(256)))).containsExactly("email");
	}

	@ParameterizedTest
	@ValueSource(strings = { "not-an-email", "andy@", " " })
	void 이메일_형식이_아니면_거부한다(String email) {
		assertThat(violatedFields(withEmail(email))).containsExactly("email");
	}

	@Test
	void 본인인증_ID가_없으면_거부한다() {
		assertThat(violatedFields(request(null, "andy@test.dev", "password123", "앤디")))
			.containsExactly("identityVerificationId");
	}

	private static SignupRequest withEmail(String email) {
		return request("mock-id", email, "password123", "앤디");
	}

	private static SignupRequest withPassword(String password) {
		return request("mock-id", "andy@test.dev", password, "앤디");
	}

	private static SignupRequest withNickname(String nickname) {
		return request("mock-id", "andy@test.dev", "password123", nickname);
	}

	private static SignupRequest request(String identityVerificationId, String email, String password,
			String nickname) {
		return new SignupRequest(identityVerificationId, email, password, nickname, Set.of(AgreementType.values()));
	}

	/** 형식이 맞는 이메일 (아이디 64자, 도메인 라벨 63자 이하) */
	private static String emailOfLength(int length) {
		String head = "a".repeat(64) + "@" + "b".repeat(63) + "." + "c".repeat(63) + ".";
		return head + "d".repeat(length - head.length() - ".dev".length()) + ".dev";
	}

	private static List<String> violatedFields(SignupRequest request) {
		return validator.validate(request).stream().map((violation) -> violation.getPropertyPath().toString()).toList();
	}

}
