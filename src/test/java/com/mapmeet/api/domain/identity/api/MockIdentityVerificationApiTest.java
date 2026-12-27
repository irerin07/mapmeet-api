package com.mapmeet.api.domain.identity.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;

import com.jayway.jsonpath.JsonPath;
import com.mapmeet.api.support.IntegrationTestSupport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

/**
 * 프로토타입용 가짜 본인인증 API. 실제 업체를 붙이기 전까지 웹에서 가입 흐름을 시연할 때 쓴다.
 */
class MockIdentityVerificationApiTest extends IntegrationTestSupport {

	@Test
	void 가짜_본인인증으로_받은_ID로_가입할_수_있다() throws Exception {
		String response = verify("홍길동", "FEMALE", "1995-03-15", "01012345678").andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.identityVerificationId").isString())
			.andReturn()
			.getResponse()
			.getContentAsString();
		String verificationId = JsonPath.read(response, "$.data.identityVerificationId");

		this.mockMvc.perform(post("/api/auth/signup").contentType(MediaType.APPLICATION_JSON).content("""
				{"identityVerificationId": "%s", "email": "andy@test.dev", "password": "password123", "nickname": "앤디",
				 "agreements": ["TERMS_OF_SERVICE", "PRIVACY_COLLECTION", "CI_RETENTION", "LOCATION_SERVICE"]}
				""".formatted(verificationId))).andExpect(status().isCreated());
	}

	@ParameterizedTest
	@ValueSource(strings = { "0101234567", "02012345678", "010-1234-5678" })
	void 휴대폰_번호는_010으로_시작하는_숫자_11자리여야_한다(String phoneNumber) throws Exception {
		verify("홍길동", "FEMALE", "1995-03-15", phoneNumber).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.fieldErrors[0].field").value("phoneNumber"));
	}

	@Test
	void 생년월일은_오늘_이전이어야_한다() throws Exception {
		// 기준일 2027-01-04
		verify("홍길동", "FEMALE", "2027-01-05", "01012345678").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.fieldErrors[0].field").value("birthDate"));
	}

	@Test
	void 생년월일_검사는_실제_시계가_아니라_업무_Clock을_기준으로_한다() throws Exception {
		// 실제 시계로는 미래인 날짜라도 업무 Clock 기준으로 지났으면 받는다
		this.clock.set(LocalDateTime.of(2030, 1, 1, 9, 0));

		verify("홍길동", "FEMALE", "2029-12-31", "01012345678").andExpect(status().isCreated());
	}

	@Test
	void 실명이_비어_있으면_인증할_수_없다() throws Exception {
		verify(" ", "MALE", "1995-03-15", "01012345678").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.fieldErrors[0].field").value("realName"));
	}

	@Test
	void 성별_값이_틀리면_400으로_알린다() throws Exception {
		verify("홍길동", "UNKNOWN", "1995-03-15", "01012345678").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("INVALID_REQUEST"));
	}

	private ResultActions verify(String realName, String gender, String birthDate, String phoneNumber)
			throws Exception {
		String body = """
				{"realName": "%s", "gender": "%s", "birthDate": "%s", "phoneNumber": "%s"}
				""".formatted(realName, gender, birthDate, phoneNumber);
		return this.mockMvc.perform(
				post("/api/auth/identity-verifications/mock").contentType(MediaType.APPLICATION_JSON).content(body));
	}

}
