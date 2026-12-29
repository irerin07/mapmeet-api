package com.mapmeet.api.domain.member.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.LocalDate;

import com.jayway.jsonpath.JsonPath;
import com.mapmeet.api.domain.identity.application.CiHasher;
import com.mapmeet.api.domain.identity.application.MockIdentity;
import com.mapmeet.api.domain.identity.infra.MockIdentityVerificationClient;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.global.common.Gender;
import com.mapmeet.api.support.IntegrationTestSupport;
import com.mapmeet.api.support.TestFixtures;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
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

	@Autowired
	PasswordEncoder passwordEncoder;

	@Autowired
	JdbcTemplate jdbcTemplate;

	@Test
	void 본인인증한_회원이_새_비밀번호를_설정하면_204이고_새_비밀번호로만_로그인된다() throws Exception {
		Member member = memberVerifiedBy(PHONE);

		reset(verification(PHONE), NEW_PASSWORD).andExpect(status().isNoContent());

		login(member.getEmail(), NEW_PASSWORD).andExpect(status().isOk());
		login(member.getEmail(), TestFixtures.RAW_PASSWORD).andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("INVALID_CREDENTIALS"));
	}

	@Test
	void 비밀번호를_재설정하면_모든_기기의_리프레시_토큰으로_더_이상_재발급할_수_없다() throws Exception {
		Member member = memberVerifiedBy(PHONE);
		String phoneToken = refreshTokenOf(login(member.getEmail(), TestFixtures.RAW_PASSWORD));
		String tabletToken = refreshTokenOf(login(member.getEmail(), TestFixtures.RAW_PASSWORD));

		reset(verification(PHONE), NEW_PASSWORD).andExpect(status().isNoContent());

		refresh(phoneToken).andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("INVALID_REFRESH_TOKEN"));
		refresh(tabletToken).andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error.code").value("INVALID_REFRESH_TOKEN"));
	}

	/** 시각은 앱이 한국 시각으로 넣는다. DB에 맡기면 DB 시간대(UTC 등)로 남는다 */
	@Test
	void 비밀번호를_재설정하면_회원의_수정_시각이_앱_시계로_남는다() throws Exception {
		Member member = memberVerifiedBy(PHONE);

		reset(verification(PHONE), NEW_PASSWORD).andExpect(status().isNoContent());

		assertThat(this.fixtures.find(Member.class, member.getId()).getUpdatedAt()).isEqualTo(this.clock.now());
	}

	@Test
	void 없는_본인인증_ID면_400_IDENTITY_VERIFICATION_NOT_FOUND() throws Exception {
		memberVerifiedBy(PHONE);

		reset("mock-unknown", NEW_PASSWORD).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("IDENTITY_VERIFICATION_NOT_FOUND"));
	}

	@Test
	void 본인인증_후_10분이_지나면_400_IDENTITY_VERIFICATION_EXPIRED이고_비밀번호가_바뀌지_않는다() throws Exception {
		Member member = memberVerifiedBy(PHONE);
		String verificationId = verification(PHONE);
		this.clock.advance(Duration.ofMinutes(10).plusSeconds(1));

		reset(verificationId, NEW_PASSWORD).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("IDENTITY_VERIFICATION_EXPIRED"));
		login(member.getEmail(), TestFixtures.RAW_PASSWORD).andExpect(status().isOk());
	}

	@Test
	void 본인인증한_사람으로_가입한_회원이_없으면_404_MEMBER_NOT_FOUND() throws Exception {
		memberVerifiedBy(PHONE);

		reset(verification("01099999999"), NEW_PASSWORD).andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("MEMBER_NOT_FOUND"))
			.andExpect(jsonPath("$.error.message").isNotEmpty());
	}

	@Test
	void 영구_정지된_회원은_403_BANNED_MEMBER이고_비밀번호가_바뀌지_않는다() throws Exception {
		Member member = memberVerifiedBy(PHONE);
		this.jdbcTemplate.update("update member set status = 'BANNED' where id = ?", member.getId());

		reset(verification(PHONE), NEW_PASSWORD).andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("BANNED_MEMBER"));
		assertThat(this.passwordEncoder.matches(TestFixtures.RAW_PASSWORD, this.jdbcTemplate
			.queryForObject("select password_hash from member where id = ?", String.class, member.getId()))).isTrue();
	}

	@Test
	void 새_비밀번호가_지금_비밀번호와_같으면_400_PASSWORD_SAME_AS_CURRENT이고_로그인은_유지된다() throws Exception {
		Member member = memberVerifiedBy(PHONE);
		String refreshToken = refreshTokenOf(login(member.getEmail(), TestFixtures.RAW_PASSWORD));

		reset(verification(PHONE), TestFixtures.RAW_PASSWORD).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("PASSWORD_SAME_AS_CURRENT"))
			.andExpect(jsonPath("$.error.message").isNotEmpty());
		refresh(refreshToken).andExpect(status().isOk());
	}

	@Test
	void 새_비밀번호가_이메일과_같으면_대소문자를_가리지_않고_400_PASSWORD_SAME_AS_EMAIL() throws Exception {
		String ciHash = this.ciHasher.hash("MOCK-CI-" + PHONE);
		this.fixtures.member((builder) -> builder.email("andy1234@test.dev").ciHash(ciHash));

		reset(verification(PHONE), "Andy1234@Test.dev").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("PASSWORD_SAME_AS_EMAIL"));
	}

	@Test
	void 새_비밀번호_형식이_틀리면_400_VALIDATION_FAILED로_틀린_칸을_알려_주고_비밀번호가_바뀌지_않는다() throws Exception {
		Member member = memberVerifiedBy(PHONE);

		reset(verification(PHONE), "short1").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"))
			.andExpect(jsonPath("$.error.fieldErrors[0].field").value("newPassword"));
		login(member.getEmail(), TestFixtures.RAW_PASSWORD).andExpect(status().isOk());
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

	private ResultActions refresh(String refreshToken) throws Exception {
		return this.mockMvc.perform(post("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON).content("""
				{"refreshToken": "%s"}""".formatted(refreshToken)));
	}

	private static String refreshTokenOf(ResultActions login) throws Exception {
		return JsonPath.read(login.andReturn().getResponse().getContentAsString(), "$.data.refreshToken");
	}

	private ResultActions login(String email, String password) throws Exception {
		return this.mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("""
				{"email": "%s", "password": "%s"}""".formatted(email, password)));
	}

}
