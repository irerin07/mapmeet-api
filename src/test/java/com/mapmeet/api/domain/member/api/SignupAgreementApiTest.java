package com.mapmeet.api.domain.member.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import com.mapmeet.api.domain.identity.application.MockIdentity;
import com.mapmeet.api.domain.identity.infra.MockIdentityVerificationClient;
import com.mapmeet.api.domain.member.domain.Gender;
import com.mapmeet.api.support.IntegrationTestSupport;
import com.mapmeet.api.support.TestClock;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;

/**
 * 가입 동의. 필수 4개(이용약관, 개인정보 수집·이용, 제재용 CI 보관, 위치정보 이용약관)와 선택 1개(마케팅 수신). 동의한 항목마다 약관 버전과 동의
 * 시각을 남긴다.
 */
class SignupAgreementApiTest extends IntegrationTestSupport {

	private static final List<String> REQUIRED = List.of("TERMS_OF_SERVICE", "PRIVACY_COLLECTION", "CI_RETENTION",
			"LOCATION_SERVICE");

	@Autowired
	MockIdentityVerificationClient identityVerifications;

	@Autowired
	JdbcTemplate jdbcTemplate;

	@Test
	void 필수_약관에_모두_동의하면_가입하고_항목마다_버전과_동의_시각을_남긴다() throws Exception {
		signup(REQUIRED).andExpect(status().isCreated());

		List<Map<String, Object>> rows = agreements();
		assertThat(rows).extracting((row) -> row.get("type"))
			.containsExactlyInAnyOrder("TERMS_OF_SERVICE", "PRIVACY_COLLECTION", "CI_RETENTION", "LOCATION_SERVICE");
		assertThat(rows).allSatisfy((row) -> {
			assertThat(row.get("version")).isEqualTo("1.0");
			assertThat(row.get("agreed_at")).isEqualTo(TestClock.DEFAULT_NOW);
		});
	}

	@Test
	void 마케팅_수신에_동의하면_함께_남기고_동의하지_않으면_남기지_않는다() throws Exception {
		signup(withMarketing()).andExpect(status().isCreated());

		assertThat(agreements()).extracting((row) -> row.get("type")).contains("MARKETING").hasSize(5);
	}

	@Test
	void 마케팅_수신에_동의하지_않아도_가입할_수_있다() throws Exception {
		signup(REQUIRED).andExpect(status().isCreated());

		assertThat(agreements()).extracting((row) -> row.get("type")).doesNotContain("MARKETING");
	}

	@ParameterizedTest
	@ValueSource(strings = { "TERMS_OF_SERVICE", "PRIVACY_COLLECTION", "CI_RETENTION", "LOCATION_SERVICE" })
	void 필수_약관을_하나라도_빼면_가입할_수_없다(String missing) throws Exception {
		List<String> agreed = REQUIRED.stream().filter((type) -> !type.equals(missing)).toList();

		signup(agreed).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("REQUIRED_AGREEMENT_MISSING"));
		assertThat(this.jdbcTemplate.queryForObject("select count(*) from member", Integer.class)).isZero();
	}

	@Test
	void 동의_항목을_보내지_않으면_400으로_알린다() throws Exception {
		send("""
				{"identityVerificationId": "%s", "email": "andy@test.dev", "password": "password123", "nickname": "앤디"}
				""".formatted(verification())).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"))
			.andExpect(jsonPath("$.error.fieldErrors[0].field").value("agreements"));
	}

	@Test
	void 없는_동의_항목을_보내면_400으로_알린다() throws Exception {
		signup(List.of("TERMS_OF_SERVICE", "PRIVACY_COLLECTION", "CI_RETENTION", "LOCATION_SERVICE", "UNKNOWN"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("INVALID_REQUEST"));
	}

	private static List<String> withMarketing() {
		return java.util.stream.Stream.concat(REQUIRED.stream(), java.util.stream.Stream.of("MARKETING")).toList();
	}

	private List<Map<String, Object>> agreements() {
		return this.jdbcTemplate.queryForList("select type, version, agreed_at from member_agreement");
	}

	private String verification() {
		return this.identityVerifications
			.create(new MockIdentity("김테스트", Gender.MALE, LocalDate.of(1990, 5, 20), "01012345678"));
	}

	private ResultActions signup(List<String> agreements) throws Exception {
		String types = String.join(", ", agreements.stream().map((type) -> "\"" + type + "\"").toList());
		return send("""
				{"identityVerificationId": "%s", "email": "andy@test.dev", "password": "password123", "nickname": "앤디",
				 "agreements": [%s]}
				""".formatted(verification(), types));
	}

	private ResultActions send(String body) throws Exception {
		return this.mockMvc.perform(post("/api/auth/signup").contentType(MediaType.APPLICATION_JSON).content(body));
	}

}
