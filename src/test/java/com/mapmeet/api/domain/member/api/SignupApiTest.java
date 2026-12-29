package com.mapmeet.api.domain.member.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.Map;
import java.util.Set;

import com.jayway.jsonpath.JsonPath;
import com.mapmeet.api.domain.identity.application.CiHasher;
import com.mapmeet.api.domain.identity.application.MockIdentity;
import com.mapmeet.api.domain.identity.infra.MockIdentityVerificationClient;
import com.mapmeet.api.domain.member.application.MemberRegisterService;
import com.mapmeet.api.domain.member.domain.AgreementType;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.global.common.Gender;
import com.mapmeet.api.global.security.JwtTokenProvider;
import com.mapmeet.api.support.IntegrationTestSupport;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.ResultActions;

/**
 * 회원가입 API. 기준 시각은 TestClock 기본값 2027-01-04 10:00.
 */
class SignupApiTest extends IntegrationTestSupport {

	private static final LocalDate ADULT_BIRTH = LocalDate.of(1990, 5, 20);

	@Autowired
	MockIdentityVerificationClient identityVerifications;

	@Autowired
	CiHasher ciHasher;

	@Autowired
	MemberRegisterService memberRegisterService;

	@Autowired
	PasswordEncoder passwordEncoder;

	@Autowired
	JdbcTemplate jdbcTemplate;

	@Autowired
	JwtTokenProvider jwtTokenProvider;

	@Test
	void 본인인증한_성인은_가입하고_실명_성별_생년월일은_인증값으로_저장된다() throws Exception {
		String verificationId = this.identityVerifications
			.create(new MockIdentity("홍길동", Gender.FEMALE, LocalDate.of(1995, 3, 15), "01012345678"));

		signup(verificationId, "andy@test.dev", "password123", "앤디").andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.memberId").isNumber());

		Map<String, Object> member = this.jdbcTemplate.queryForMap("select * from member where nickname = '앤디'");
		assertThat(member.get("email")).isEqualTo("andy@test.dev");
		assertThat(member.get("real_name")).isEqualTo("홍길동");
		assertThat(member.get("gender")).isEqualTo("FEMALE");
		assertThat(member.get("birth_date")).hasToString("1995-03-15");
		assertThat(member.get("role")).isEqualTo("USER");
		assertThat(member.get("status")).isEqualTo("ACTIVE");
		assertThat(member.get("verification_level")).isEqualTo("PHONE");
		String ci = this.identityVerifications.find(verificationId).orElseThrow().ci();
		assertThat(member.get("ci_hash")).isEqualTo(this.ciHasher.hash(ci)).isNotEqualTo(ci);
		assertThat(this.passwordEncoder.matches("password123", (String) member.get("password_hash"))).isTrue();
	}

	/** 동의 없이 회원만 남으면, 다시 가입하려 해도 이미 가입한 사람으로 막힌다 */
	@Test
	void 회원을_저장한_뒤_동의_저장이_실패하면_회원도_남지_않는다() {
		Member member = Member.builder()
			.email("andy@test.dev")
			.passwordHash("hash")
			.realName("홍길동")
			.gender(Gender.MALE)
			.birthDate(ADULT_BIRTH)
			.ciHash(this.ciHasher.hash("ci"))
			.nickname("앤디")
			.build();
		Set<AgreementType> unsavable = Collections.singleton(null);

		assertThatThrownBy(() -> this.memberRegisterService.register(member, unsavable))
			.isInstanceOf(NullPointerException.class);

		assertThat(member.getId()).isNotNull();
		assertThat(memberCount()).isZero();
	}

	@Test
	void 없는_본인인증_ID로는_가입할_수_없다() throws Exception {
		signup("mock-unknown", "andy@test.dev", "password123", "앤디").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("IDENTITY_VERIFICATION_NOT_FOUND"))
			.andExpect(jsonPath("$.error.message").isNotEmpty());
		assertThat(memberCount()).isZero();
	}

	@Test
	void 만_19세_생일_하루_전에는_가입할_수_없다() throws Exception {
		// 기준일 2027-01-04 → 2008-01-05생은 아직 만 18세
		String verificationId = verification(LocalDate.of(2008, 1, 5), "01000000001");

		signup(verificationId, "young@test.dev", "password123", "미성년").andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("UNDERAGE"));
		assertThat(memberCount()).isZero();
	}

	@Test
	void 만_19세_생일_당일에는_가입할_수_있다() throws Exception {
		String verificationId = verification(LocalDate.of(2008, 1, 4), "01000000002");

		signup(verificationId, "adult@test.dev", "password123", "성인").andExpect(status().isCreated());
	}

	@Test
	void 윤년_2월_29일생은_만_19세가_되는_해_2월_28일에는_가입할_수_없다() throws Exception {
		// 생일이 없는 해에는 2월 말일이 지나야 만 나이가 찬다 (민법 제160조)
		this.clock.set(LocalDateTime.of(2027, 2, 28, 23, 0));
		String verificationId = verification(LocalDate.of(2008, 2, 29), "01000000003");

		signup(verificationId, "leap@test.dev", "password123", "윤년생").andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("UNDERAGE"));
	}

	@Test
	void 윤년_2월_29일생은_만_19세가_되는_해_3월_1일부터_가입할_수_있다() throws Exception {
		this.clock.set(LocalDateTime.of(2027, 3, 1, 0, 0));
		String verificationId = verification(LocalDate.of(2008, 2, 29), "01000000004");

		signup(verificationId, "leap2@test.dev", "password123", "윤년생둘").andExpect(status().isCreated());
	}

	@Test
	void 이미_가입한_본인인증으로는_다시_가입할_수_없다() throws Exception {
		signup(verification(ADULT_BIRTH, "01011112222"), "first@test.dev", "password123", "처음")
			.andExpect(status().isCreated());

		// 같은 휴대폰 = 같은 사람(같은 CI). 이메일·닉네임을 바꿔도 막는다
		signup(verification(ADULT_BIRTH, "01011112222"), "second@test.dev", "password123", "두번째")
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("ALREADY_REGISTERED"));
		assertThat(memberCount()).isOne();
	}

	@Test
	void 이미_쓰는_이메일로는_가입할_수_없고_대소문자가_달라도_같은_이메일이다() throws Exception {
		signup(verification(ADULT_BIRTH, "01022223333"), "andy@test.dev", "password123", "앤디")
			.andExpect(status().isCreated());

		signup(verification(ADULT_BIRTH, "01033334444"), "ANDY@test.dev", "password123", "다른사람")
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("DUPLICATE_EMAIL"));
		assertThat(memberCount()).isOne();
	}

	@Test
	void 이미_쓰는_닉네임으로는_가입할_수_없고_대소문자가_달라도_같은_닉네임이다() throws Exception {
		signup(verification(ADULT_BIRTH, "01044445555"), "one@test.dev", "password123", "Andy")
			.andExpect(status().isCreated());

		signup(verification(ADULT_BIRTH, "01055556666"), "two@test.dev", "password123", "andy")
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("DUPLICATE_NICKNAME"));
		assertThat(memberCount()).isOne();
	}

	@Test
	void 이메일은_앞뒤_공백을_지우고_소문자로_저장한다() throws Exception {
		signup(verification(ADULT_BIRTH, "01066667777"), " Andy@Test.DEV ", "password123", "앤디")
			.andExpect(status().isCreated());

		assertThat(this.jdbcTemplate.queryForObject("select email from member", String.class))
			.isEqualTo("andy@test.dev");
	}

	@Test
	void 재가입_제한_기간에는_같은_본인인증으로_가입할_수_없다() throws Exception {
		String verificationId = verification(ADULT_BIRTH, "01077778888");
		restrictRejoin(verificationId, this.clock.now().plusSeconds(1));

		signup(verificationId, "back@test.dev", "password123", "돌아옴").andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("REJOIN_RESTRICTED"));
		assertThat(memberCount()).isZero();
	}

	@Test
	void 재가입_제한이_끝나는_시각부터는_가입할_수_있다() throws Exception {
		String verificationId = verification(ADULT_BIRTH, "01088889999");
		restrictRejoin(verificationId, this.clock.now());

		signup(verificationId, "back@test.dev", "password123", "돌아옴").andExpect(status().isCreated());
	}

	@Test
	void 제재_이력이_있는_회원은_탈퇴_후_1년간_다시_가입할_수_없다() throws Exception {
		long memberId = signupAndGetId(verification(ADULT_BIRTH, "01099990000"), "bad@test.dev", "제재회원");
		this.jdbcTemplate.update(
				"insert into sanction (member_id, type, starts_at, ends_at) values (?, 'RESTRICT_7D', ?, ?)", memberId,
				this.clock.now().minusDays(30), this.clock.now().minusDays(23));
		this.jdbcTemplate.update("call withdraw_member(?, ?)", memberId, this.clock.now());

		signup(verification(ADULT_BIRTH, "01099990000"), "bad2@test.dev", "password123", "다시옴")
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("REJOIN_RESTRICTED"));
	}

	@Test
	void 본인인증_후_10분까지는_가입할_수_있다() throws Exception {
		String verificationId = verification(ADULT_BIRTH, "01033334444");
		this.clock.advance(Duration.ofMinutes(10));

		signup(verificationId, "andy@test.dev", "password123", "앤디").andExpect(status().isCreated());
	}

	@Test
	void 본인인증_후_10분이_지나면_다시_인증해야_한다() throws Exception {
		String verificationId = verification(ADULT_BIRTH, "01033334444");
		this.clock.advance(Duration.ofMinutes(10).plusSeconds(1));

		signup(verificationId, "andy@test.dev", "password123", "앤디").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("IDENTITY_VERIFICATION_EXPIRED"));
		assertThat(memberCount()).isZero();
	}

	@Test
	void 가입에_실패하면_같은_본인인증으로_다시_시도할_수_있다() throws Exception {
		signup(verification(ADULT_BIRTH, "01055556666"), "taken@test.dev", "password123", "앤디")
			.andExpect(status().isCreated());
		String verificationId = verification(ADULT_BIRTH, "01077778888");

		// 닉네임 중복으로 실패해도 본인인증을 다시 받지 않는다 (실제 업체는 인증마다 비용이 든다)
		signup(verificationId, "mine@test.dev", "password123", "앤디").andExpect(status().isConflict());
		signup(verificationId, "mine@test.dev", "password123", "앤디2").andExpect(status().isCreated());
	}

	@Test
	void 가입에_성공한_본인인증_ID는_다시_쓸_수_없다() throws Exception {
		String verificationId = verification(ADULT_BIRTH, "01099990000");
		signup(verificationId, "first@test.dev", "password123", "처음").andExpect(status().isCreated());

		// 인증 ID를 따로 소모하지 않아도 CI 유니크 제약이 1회 사용을 보장한다
		signup(verificationId, "second@test.dev", "password123", "두번째").andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("ALREADY_REGISTERED"));
	}

	@Test
	void 제재_이력이_없는_탈퇴_회원은_바로_다시_가입할_수_있다() throws Exception {
		long memberId = signupAndGetId(verification(ADULT_BIRTH, "01012121212"), "again@test.dev", "재가입");
		this.jdbcTemplate.update("call withdraw_member(?, ?)", memberId, this.clock.now());

		// 탈퇴하면 이메일·닉네임·CI가 회원 행에서 지워지므로 같은 값으로 다시 가입할 수 있다
		signup(verification(ADULT_BIRTH, "01012121212"), "again@test.dev", "password123", "재가입")
			.andExpect(status().isCreated());
	}

	@Test
	void 가입하면_바로_로그인된_상태로_액세스_토큰과_리프레시_토큰을_준다() throws Exception {
		String body = signup(verification(ADULT_BIRTH, "01034343434"), "auto@test.dev", "password123", "자동")
			.andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString();
		long memberId = ((Number) JsonPath.read(body, "$.data.memberId")).longValue();
		String accessToken = JsonPath.read(body, "$.data.accessToken");
		String refreshToken = JsonPath.read(body, "$.data.refreshToken");

		assertThat(this.jwtTokenProvider.authenticate(accessToken).orElseThrow().getPrincipal()).isEqualTo(memberId);
		this.mockMvc.perform(post("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON).content("""
				{"refreshToken": "%s"}""".formatted(refreshToken))).andExpect(status().isOk());
	}

	private void restrictRejoin(String verificationId, LocalDateTime expiresAt) {
		String ci = this.identityVerifications.find(verificationId).orElseThrow().ci();
		this.jdbcTemplate.update(
				"insert into rejoin_restriction (ci_hash, reason, expires_at) values (?, 'SANCTIONED', ?)",
				this.ciHasher.hash(ci), expiresAt);
	}

	private long signupAndGetId(String verificationId, String email, String nickname) throws Exception {
		signup(verificationId, email, "password123", nickname).andExpect(status().isCreated());
		return this.jdbcTemplate.queryForObject("select id from member where email = ?", Long.class, email);
	}

	private String verification(LocalDate birthDate, String phoneNumber) {
		return this.identityVerifications.create(new MockIdentity("김테스트", Gender.MALE, birthDate, phoneNumber));
	}

	private int memberCount() {
		return this.jdbcTemplate.queryForObject("select count(*) from member", Integer.class);
	}

	private ResultActions signup(String verificationId, String email, String password, String nickname)
			throws Exception {
		String body = """
				{"identityVerificationId": "%s", "email": "%s", "password": "%s", "nickname": "%s",
				 "agreements": ["TERMS_OF_SERVICE", "PRIVACY_COLLECTION", "CI_RETENTION", "LOCATION_SERVICE"]}
				""".formatted(verificationId, email, password, nickname);
		return this.mockMvc.perform(post("/api/auth/signup").contentType(MediaType.APPLICATION_JSON).content(body));
	}

}
