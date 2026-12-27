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

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

/**
 * 회원가입 입력 오류가 400 오류 형식으로 나가는지 오류 코드마다 하나씩 확인한다. 칸마다의 형식과 경계값은 SignupRequestTest가 검사한다.
 */
class SignupValidationApiTest extends IntegrationTestSupport {

	@Autowired
	MockIdentityVerificationClient identityVerifications;

	@Test
	void 이메일이_255자를_넘으면_서버_오류가_아니라_400으로_알린다() throws Exception {
		signup(emailOfLength(256), "password123", "앤디").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"))
			.andExpect(jsonPath("$.error.fieldErrors[0].field").value("email"))
			.andExpect(jsonPath("$.error.fieldErrors[0].message").value("이메일은 255자까지 입력할 수 있습니다."));
	}

	@Test
	void 비밀번호가_이메일과_같으면_가입할_수_없다() throws Exception {
		signup("andy1234@test.dev", "ANDY1234@test.dev", "앤디").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("PASSWORD_SAME_AS_EMAIL"));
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
