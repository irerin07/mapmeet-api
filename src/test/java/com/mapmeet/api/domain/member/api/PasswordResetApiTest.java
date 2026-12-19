package com.mapmeet.api.domain.member.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;

import com.mapmeet.api.domain.identity.application.CiHasher;
import com.mapmeet.api.domain.identity.application.MockIdentity;
import com.mapmeet.api.domain.identity.infra.MockIdentityVerificationClient;
import com.mapmeet.api.domain.member.domain.Gender;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.support.IntegrationTestSupport;
import com.mapmeet.api.support.TestFixtures;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

/**
 * 비밀번호 재설정 API. 본인인증을 다시 하고, 그 결과의 CI 해시로 회원을 찾아 새 비밀번호를 설정한다. 기준 시각은 TestClock 기본값
 * 2027-01-04 10:00.
 */
class PasswordResetApiTest extends IntegrationTestSupport {

	private static final String PHONE = "01012345678";

	private static final String NEW_PASSWORD = "newpassword9";

	@Autowired
	MockIdentityVerificationClient identityVerifications;

	@Autowired
	CiHasher ciHasher;

	@Test
	void 본인인증한_회원이_새_비밀번호를_설정하면_204이고_새_비밀번호로만_로그인된다() throws Exception {
		Member member = memberVerifiedBy(PHONE);

		reset(verification(PHONE), NEW_PASSWORD).andExpect(status().isNoContent());

		login(member.getEmail(), NEW_PASSWORD).andExpect(status().isOk());
		login(member.getEmail(), TestFixtures.RAW_PASSWORD).andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("INVALID_CREDENTIALS"));
	}

	/** 이 휴대폰 번호로 본인인증하면 나오는 CI로 가입한 회원 */
	private Member memberVerifiedBy(String phone) {
		String ciHash = this.ciHasher.hash("MOCK-CI-" + phone);
		return this.fixtures.member((builder) -> builder.ciHash(ciHash));
	}

	private String verification(String phone) {
		return this.identityVerifications.create(new MockIdentity("홍길동", Gender.MALE, LocalDate.of(1995, 1, 1), phone));
	}

	private ResultActions reset(String identityVerificationId, String newPassword) throws Exception {
		return this.mockMvc.perform(post("/api/auth/password-reset").contentType(MediaType.APPLICATION_JSON)
			.content("""
					{"identityVerificationId": "%s", "newPassword": "%s"}""".formatted(identityVerificationId,
					newPassword)));
	}

	private ResultActions login(String email, String password) throws Exception {
		return this.mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("""
				{"email": "%s", "password": "%s"}""".formatted(email, password)));
	}

}
