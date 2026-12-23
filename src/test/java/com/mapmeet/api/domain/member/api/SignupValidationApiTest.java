package com.mapmeet.api.domain.member.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;

import com.mapmeet.api.domain.identity.application.MockIdentity;
import com.mapmeet.api.domain.identity.infra.MockIdentityVerificationClient;
import com.mapmeet.api.global.common.Gender;
import com.mapmeet.api.support.IntegrationTestSupport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

/**
 * 회원가입 입력 규칙. 비밀번호 10~64자(영문+숫자 필수, 공백·한글 불가), 닉네임 2~12자(한글·영문·숫자).
 */
class SignupValidationApiTest extends IntegrationTestSupport {

	/** 64자 (애너테이션 값으로 쓰려면 컴파일 시점 상수여야 해서 그대로 적는다) */
	private static final String LONGEST_PASSWORD = "abcdefghij" + "abcdefghij" + "abcdefghij" + "abcdefghij"
			+ "abcdefghij" + "abcdefghij" + "abc1";

	@Autowired
	MockIdentityVerificationClient identityVerifications;

	@ParameterizedTest
	@ValueSource(strings = { "password1", "abcdefghij", "1234567890", "password 123", "비밀번호abc123" })
	void 비밀번호_규칙에_맞지_않으면_가입할_수_없다(String password) throws Exception {
		signup("andy@test.dev", password, "앤디").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"))
			.andExpect(jsonPath("$.error.fieldErrors[0].field").value("password"));
	}

	@Test
	void 비밀번호는_65자부터_가입할_수_없다() throws Exception {
		signup("andy@test.dev", LONGEST_PASSWORD + "b", "앤디").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.fieldErrors[0].field").value("password"));
	}

	@ParameterizedTest
	@ValueSource(strings = { "password12", LONGEST_PASSWORD, "p@ss!word#1" })
	void 비밀번호는_10자부터_64자까지_특수문자를_섞어_쓸_수_있다(String password) throws Exception {
		signup("andy@test.dev", password, "앤디").andExpect(status().isCreated());
	}

	@Test
	void 비밀번호가_이메일과_같으면_가입할_수_없다() throws Exception {
		signup("andy1234@test.dev", "ANDY1234@test.dev", "앤디").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("PASSWORD_SAME_AS_EMAIL"));
	}

	@ParameterizedTest
	@ValueSource(strings = { "가", "가나다라마바사아자차카타파", "앤 디", "앤디!", "ㄱㄴ" })
	void 닉네임_규칙에_맞지_않으면_가입할_수_없다(String nickname) throws Exception {
		signup("andy@test.dev", "password123", nickname).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"))
			.andExpect(jsonPath("$.error.fieldErrors[0].field").value("nickname"));
	}

	@ParameterizedTest
	@ValueSource(strings = { "가나", "가나다라마바사아자차카타", "Andy앤디2" })
	void 닉네임은_한글_영문_숫자로_2자부터_12자까지_쓸_수_있다(String nickname) throws Exception {
		signup("andy@test.dev", "password123", nickname).andExpect(status().isCreated());
	}

	@ParameterizedTest
	@ValueSource(strings = { "not-an-email", "andy@", " " })
	void 이메일_형식이_아니면_가입할_수_없다(String email) throws Exception {
		signup(email, "password123", "앤디").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.fieldErrors[0].field").value("email"));
	}

	@Test
	void 이메일은_255자까지_가입할_수_있다() throws Exception {
		signup(emailOfLength(255), "password123", "앤디").andExpect(status().isCreated());
	}

	@Test
	void 이메일이_255자를_넘으면_서버_오류가_아니라_400으로_알린다() throws Exception {
		signup(emailOfLength(256), "password123", "앤디").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"))
			.andExpect(jsonPath("$.error.fieldErrors[0].field").value("email"))
			.andExpect(jsonPath("$.error.fieldErrors[0].message").value("이메일은 255자까지 입력할 수 있습니다."));
	}

	@Test
	void 본인인증_ID가_없으면_가입할_수_없다() throws Exception {
		send("""
				{"email": "andy@test.dev", "password": "password123", "nickname": "앤디",
				 "agreements": ["TERMS_OF_SERVICE", "PRIVACY_COLLECTION", "CI_RETENTION", "LOCATION_SERVICE"]}
				""").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.fieldErrors[0].field").value("identityVerificationId"));
	}

	@Test
	void 요청_본문이_JSON이_아니면_400으로_알린다() throws Exception {
		send("{ 깨진 json").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("INVALID_REQUEST"));
	}

	private ResultActions signup(String email, String password, String nickname) throws Exception {
		String verificationId = this.identityVerifications
			.create(new MockIdentity("김테스트", Gender.MALE, LocalDate.of(1990, 5, 20), "01012345678"));
		return send("""
				{"identityVerificationId": "%s", "email": "%s", "password": "%s", "nickname": "%s",
				 "agreements": ["TERMS_OF_SERVICE", "PRIVACY_COLLECTION", "CI_RETENTION", "LOCATION_SERVICE"]}
				""".formatted(verificationId, email, password, nickname));
	}

	/** 형식이 맞는 이메일 (아이디 64자, 도메인 라벨 63자 이하) */
	private static String emailOfLength(int length) {
		String head = "a".repeat(64) + "@" + "b".repeat(63) + "." + "c".repeat(63) + ".";
		return head + "d".repeat(length - head.length() - ".dev".length()) + ".dev";
	}

	private ResultActions send(String body) throws Exception {
		return this.mockMvc.perform(post("/api/auth/signup").contentType(MediaType.APPLICATION_JSON).content(body));
	}

}
